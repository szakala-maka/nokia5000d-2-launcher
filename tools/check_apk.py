"""Check the signed release assets against the supplied 03.50 applications."""
from pathlib import Path
import io
import sys
import zipfile
import json
import hashlib
from PIL import Image

def sha(data):
    return hashlib.sha256(data).hexdigest()

base=Path('build/0350/content/ej_gre')
games={'Backgammon II':'gammon','City Bloxx':'bloxx','Snake III':'snake'}
native={'Calculator':('assets/calc/','images/',6),'Converter':('assets/converter/','',32)}
with zipfile.ZipFile(sys.argv[1]) as apk:
    assert apk.testzip() is None
    files=apk.namelist()
    assert not any(name.endswith(('.mcusw','.ppm_el','.ppm_ej','.jks','.class')) for name in files)
    for name in ('art','themes','font','pictures','tones','single','icons','jme','calc','converter'):
        for f in (Path('app/src/main/assets')/name).rglob('*'):
            if f.is_file():
                assert apk.read(f.relative_to('app/src/main').as_posix())==f.read_bytes(),f
    for name in files:
        if name.startswith('assets/') and name.endswith(('.png','.gif','.jpg')):
            with Image.open(io.BytesIO(apk.read(name))) as image:
                image.load()
                if name.startswith('assets/single/'):
                    assert image.size==(170,170)
    count=0
    for app in json.loads((base/'jars.json').read_text()):
        if app['name'] in native:
            path,source,expected=native[app['name']]
            graphics=[name for name in files if name.startswith(path) and name.endswith('.png')]
            assert len(graphics)==expected,app['name']
            with zipfile.ZipFile(base/'fs'/app['path']) as original:
                for name in graphics:
                    assert apk.read(name)==original.read(source+name[len(path):]),name
            print(app['name'],app['version'],len(graphics),'original graphics')
            count+=len(graphics)
            continue
        if app['name'] not in games:
            continue
        path='assets/jme/'+games[app['name']]+'/suite.jar'
        with zipfile.ZipFile(io.BytesIO(apk.read(path))) as suite, zipfile.ZipFile(base/'fs'/app['path']) as original:
            assert suite.read('classes.dex').startswith(b'dex\n')
            resources=[n for n in original.namelist() if not n.endswith(('.class','/'))]
            for n in resources:
                assert suite.read(n)==original.read(n),n
            count+=len(resources)
            print(app['name'],app['version'],len(resources),'original resources')
    print(count,'resources verified')
print(sha(Path(sys.argv[1]).read_bytes()))
