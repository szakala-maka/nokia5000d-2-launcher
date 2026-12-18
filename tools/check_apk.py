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
    assert sha(apk.read('assets/startup/wakeup.mid'))=='ead12d740f9fb87e313d759b2a07404cffb80d2a799e9bdf178a57d4154a7f8e'
    for name in ('art','themes','font','pictures','tones','single','icons','jme','calc','converter','opera','download','recorder','startup'):
        for f in (Path('app/src/main/assets')/name).rglob('*'):
            if f.is_file():
                packed=apk.read(f.relative_to('app/src/main').as_posix())
                original=f.read_bytes()
                if f.name=='metadata.properties':
                    packed,original=(v.replace(b'\r\n',b'\n') for v in (packed,original))
                assert packed==original,f
    for name in files:
        if name.startswith('assets/') and name.endswith(('.png','.gif','.jpg')):
            with Image.open(io.BytesIO(apk.read(name))) as image:
                image.load()
                if name.startswith('assets/single/'):
                    assert image.size==(170,170)
    count=0
    for app in json.loads((base/'jars.json').read_text()):
        if app['name']=='Download!':
            with zipfile.ZipFile(base/'fs'/app['path']) as jar:
                bg=Image.open(io.BytesIO(jar.read('graphics/skin_tabview_bg.png'))).convert('RGBA')
                for f in (Path('app/src/main/assets/download')).glob('*.png'):
                    data=apk.read('assets/download/'+f.name)
                    if f.stem in ('tabs','list'):
                        part=bg.crop((0,0,240,83) if f.stem=='tabs' else (0,83,240,248))
                        assert Image.open(io.BytesIO(data)).convert('RGBA').tobytes()==part.tobytes()
                    else:
                        assert data==jar.read('graphics/'+f.name)
            count+=15
            print('Download! 15 images')
        if app['name']=='Opera Mini':
            import opera_art as op
            with zipfile.ZipFile(base/'fs'/app['path']) as jar:
                data=dict(enumerate(op.resources(jar.read('t'))))
                data.update(enumerate(op.resources(jar.read('v')),64))
                images={label:data[i] for i,label in op.ART.items()}
                images['logo']=jar.read('i.png')
                for i in [66,67]:
                    for _,title,_,icon,_ in op.presets(data[i]):
                        images[title.lower().removesuffix('.com')]=icon
                assert len(images)==27
                for name,raw in images.items():
                    decoded=op.decode(raw).convert('RGBA')
                    saved=Image.open(io.BytesIO(apk.read('assets/opera/'+name+'.png'))).convert('RGBA')
                    assert saved.size==decoded.size and saved.tobytes()==decoded.tobytes(),name
                count+=len(images)
                print('Opera Mini 27 images')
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
