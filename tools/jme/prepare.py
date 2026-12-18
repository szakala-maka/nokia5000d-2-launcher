"""Build only the three pinned firmware games. Run from the repository root."""
import hashlib
import io
import os
from pathlib import Path
import re
import struct
import subprocess
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[2]
GAMES = ROOT / 'build/0350/content/ej_gre/fs/predefjava/predefgames'
ASSETS = ROOT / 'app/src/main/assets/jme'
SOURCES = ROOT / 'app/src/main/java/org/retro/nokia/jme'
SDK = Path(os.environ.get('ANDROID_HOME') or os.environ['ANDROID_SDK_ROOT'])
ANDROID = SDK / 'platforms/android-36/android.jar'
D8 = SDK / 'build-tools/36.0.0/lib/d8.jar'
SUITES = {
    'gammon': ('bkg2_en_de_ru-RU_bg-BG_uk-UA_ro-RO.jar',
               'ba9429d33578c514bb022e24e4b3b1f33ab0c31f7e04ee5c5268f7ad11231604'),
    'bloxx': ('bloxx_en_de_ru-RU_bg-BG_ro-RO_uk-UA_az-AZ.jar',
              '3c05241c45217995cfe8114eaae98dc15bb0cf42cc58c165dc42afa31b0a3b33'),
    'snake': ('snake3d_en_de_ru-RU_bg-BG_uk-UA_ro-RO.jar',
              'cb101c9ffbc8dded58a2c10276b60b4cfd728378b7dc2b2a3e88daed8ca0c455'),
}
PREFIX = b'org/retro/nokia/jme/'
REMAP = {
    b'javax/bluetooth/': PREFIX + b'OfflineBluetooth$',
    b'javax/microedition/': PREFIX + b'midp/',
    b'javax/wireless/messaging/': PREFIX + b'wma/',
    b'com/nokia/mid/ui/': PREFIX + b'nokia/',
    b'java/lang/System': PREFIX + b'JmeSystem',
}


class ClassFile:
    """Read JVM names/descriptors without decoding or normalizing modified UTF-8."""
    def __init__(self, data, translate=False):
        source = io.BytesIO(data)

        def u2():
            return int.from_bytes(source.read(2), 'big')

        if source.read(4) != b'\xca\xfe\xba\xbe':
            raise ValueError('Bad class')
        source.read(4)
        pool = [None] * u2()
        out = bytearray(data[:source.tell()])
        index = 1
        while index < len(pool):
            tag = source.read(1)[0]
            out.append(tag)
            if tag == 1:
                value = source.read(u2())
                if translate:
                    for old, new in REMAP.items():
                        value = value.replace(old, new)
                pool[index] = value
                out.extend(struct.pack('>H', len(value)) + value)
            else:
                size = {3:4, 4:4, 5:8, 6:8, 7:2, 8:2, 9:4, 10:4, 11:4, 12:4,
                        15:3, 16:2, 17:4, 18:4, 19:2, 20:2}[tag]
                raw = source.read(size)
                out.extend(raw)
                if tag in (7, 9, 10, 11, 12):
                    pool[index] = (tag, *struct.unpack('>H' if tag == 7 else '>HH', raw))
                if tag in (5, 6):
                    index += 1
            index += 1
        self.translated = out + data[source.tell():] if translate else None

        def name(i):
            return pool[pool[i][1]]

        u2()
        self.name = name(u2())
        base = u2()
        self.parents = ([name(base)] if base else []) + [name(u2()) for _ in range(u2())]
        self.members = set()
        for kind in ('field', 'method'):
            for _ in range(u2()):
                u2()
                self.members.add((pool[u2()], pool[u2()]))
                for _ in range(u2()):
                    u2()
                    source.seek(int.from_bytes(source.read(4), 'big'), 1)
        self.types, self.refs = set(), set()
        if translate:
            for entry in pool:
                if isinstance(entry, tuple):
                    if entry[0] == 7:
                        self.types.add(pool[entry[1]])
                    elif entry[0] in (9, 10, 11):
                        _, owner, nt = entry
                        _, member, desc = pool[nt]
                        self.refs.add((name(owner), pool[member], pool[desc]))
                elif isinstance(entry, bytes):
                    self.types.update(re.findall(rb'L(org/retro/nokia/jme/[\w/$]+);', entry))


def verify(classes, runtime):
    known = {c.name: c for c in [*runtime, *classes]}
    missing = set()
    with zipfile.ZipFile(ANDROID) as platform:
        def resolve(owner, member=None):
            if owner.startswith(b'['):
                return True
            if owner not in known:
                path = owner.decode() + '.class'
                if path not in platform.NameToInfo:
                    return False
                known[owner] = ClassFile(platform.read(path))
            target = known[owner]
            if not member or member in target.members:
                return True
            return member[0] != b'<init>' and any(resolve(p, member) for p in target.parents)

        for cls in classes:
            for owner in cls.types:
                if not resolve(owner):
                    missing.add(owner)
            for owner, name, desc in cls.refs:
                if not resolve(owner, (name, desc)):
                    missing.add(owner + b'.' + name + desc)
    if missing:
        raise ValueError('Unresolved JVM references:\n' + b'\n'.join(sorted(missing)).decode())


def dex(source, output, *extra):
    subprocess.run(['java', '-Xmx384m', '-cp', D8, 'com.android.tools.r8.D8',
                    '--thread-count', '2', '--min-api', '26', '--lib', ANDROID,
                    *extra, '--output', output, source], check=True)


def put(archive, name, data):
    archive.writestr(zipfile.ZipInfo(name), data, zipfile.ZIP_DEFLATED)


def prepare(work, app, runtime, library):
    filename, digest = SUITES[app]
    data = (GAMES / filename).read_bytes()
    if hashlib.sha256(data).hexdigest() != digest:
        raise ValueError('Unexpected firmware game ' + filename)
    translated = work / (app + '.jar')
    compiled = work / (app + '.zip')
    with zipfile.ZipFile(io.BytesIO(data)) as original:
        manifest = original.read('META-INF/MANIFEST.MF').replace(b'\r\n ', b'')
        main = re.search(rb'^MIDlet-1:.*?,.*?,\s*([.\w$]+)', manifest, re.M)[1].decode()
        classes = []
        with zipfile.ZipFile(translated, 'w') as archive:
            for path in original.namelist():
                if path.endswith('.class'):
                    cls = ClassFile(original.read(path), True)
                    classes.append(cls)
                    put(archive, path, cls.translated)
        if main.replace('.', '/').encode() not in {c.name for c in classes}:
            raise ValueError('Missing MIDlet ' + main)
        verify(classes, runtime)
        dex(translated, compiled, '--classpath', library)
        target = ASSETS / app
        target.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(compiled) as output, zipfile.ZipFile(work / 'suite.jar', 'w') as suite:
            put(suite, 'classes.dex', output.read('classes.dex'))
            for path in original.namelist():
                if not path.endswith(('.class', '/')):
                    put(suite, path, original.read(path))
        (work / 'suite.jar').replace(target / 'suite.jar')
        (target / 'metadata.properties').write_bytes(f'app={app}\nmain={main}\n'.encode())
        print(f'{app}: {len(classes)} classes linked and compiled, {main}', flush=True)


def build():
    build_dir = ROOT / 'build/jme'
    build_dir.mkdir(exist_ok=True, parents=True)
    with tempfile.TemporaryDirectory(dir=build_dir) as tmp:
        work = Path(tmp)
        classes = work / 'classes'
        subprocess.run(['javac', '--release', '17', '-encoding', 'UTF-8', '-classpath', ANDROID,
                        '-sourcepath', ROOT / 'app/src/main/java',
                        '-d', classes, *sorted(SOURCES.rglob('*.java'))], check=True)
        library = work / 'runtime.jar'
        runtime = []
        with zipfile.ZipFile(library, 'w') as archive:
            for path in classes.rglob('*.class'):
                data = path.read_bytes()
                runtime.append(ClassFile(data))
                put(archive, path.relative_to(classes).as_posix(), data)
        dex(library, work / 'runtime.zip')
        for app in SUITES:
            prepare(work, app, runtime, library)


if __name__ == '__main__':
    build()
