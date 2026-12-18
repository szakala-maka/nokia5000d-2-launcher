"""Curate the decoded RM-362 graphics and gallery for the Android build."""
from pathlib import Path
from shutil import copyfile
import xml.etree.ElementTree as ET
from PIL import Image
import re
from graphics import bitmap, uint

assets=Path('app/src/main/assets')
content=Path('build/content/el_gre')
ppm=Path('build/graphics')

def stage(src, dest):
    path=assets/dest
    path.parent.mkdir(parents=True,exist_ok=True)
    copyfile(src,path)

for i in [*range(118,136),*range(138,149),540,690,693,641,362,363,364,365,810,812,813,815,820,*range(927,943),
          220,458,459,460,469,470,471,472,473,505,590,660,661,662,663,665,666,667,668,0,1,112,113,218,227,228,233,244,248,250,271,*range(283,337+1),*range(340,355),
          151,154,156,160,247,267,264,268,368,415,436,448,450,516,517,518,520,553,589,616,624,
          242,269,356,359,360,369,613,614,615,617,646,
          407,409,411,413,414,420,421,422,423,425,426,428,429,432,433,434,435,437,468,
          *range(720,746,2),754,759,762,763,805,807,808,817,818,819]:
    for src in ppm.glob(f'{i}*.png'):
        if src.stem.split('-')[0]==str(i):
            stage(src,'art/'+src.name)
stage(ppm/"689-1.png","art/stop.png")
# Incoming, outgoing and connected caller-ID strips. Preserve all frames in order.
for i,frames in [(14,36),(15,36),(16,45)]:
    strip=Image.new('RGBA',(240,12*frames))
    for j in range(frames):
        source=ppm/(str(i)+(f'-{j}' if j else '')+'.png')
        strip.paste(Image.open(source),(0,12*j))
    strip.save(assets/f'art/cli-{i}.png')
for i in [3,5,8]:
    stage(ppm/f'{i}.png',f'art/{i}.png')
for icon,source in [('name',260),('mobile',663),('home',660)]:
    Image.open(ppm/f'{source}.png').crop((1,1,23,23)).save(assets/f'art/contact-{icon}.png')
for src in (content/'icons').glob('*.png'):
    stage(src,'icons/'+src.name)
for src in (content/'fs/predefgallery').rglob('*'):
    if src.suffix in ('.jpg','.gif','.mid','.aac'):
        stage(src,('pictures/' if src.suffix in ('.jpg','.gif') else 'tones/')+src.name)
for i,n in enumerate(['SMS','Clock alert','Entice','Camera shutter sound','Wakeup','Camera selftimer',
                      'Ascending','Beep once','Special','Email','Signal','AOL IM','ICQ IM','MSN IM',
                      'Yahoo IM','Nokia tune']):
    stage(ppm/f'{i}.mid',f'tones/{n}.mid')
for theme in [*(content/'themes').iterdir(),*(d.parent for d in Path('build/content/el_black/themes').glob('*/theme.xml'))]:
    sources={}
    if (theme/'theme.xml').exists():
        for key,pattern in [('wall','*_wp.jpg'),('list','*_bg.jpg'),('menu','*_bg.jpg'),
                            ('grid','grid_menu_select*'),('bar','list_menu_select*'),('screen','*_scrsver.gif')]:
            sources[key]=next(theme.glob(pattern))
    else:
        root=ET.parse(theme/'theme_descriptor.xml')
        for key,tag,field in [('wall','wallpaper','main_display_graphics'),('menu','background','grid_menu_bg'),
                          ('list','background','main_default_bg'),('bar','highlight','list'),
                          ('grid','highlight','grid'),('screen','screensaver','main_display_graphics')]:
            node=root.find(tag)
            if node is not None and node.get(field):
                sources[key]=theme/node.get(field)
    for key,src in sources.items():
        out=assets/'themes'/theme.name.rstrip('2')
        out.mkdir(parents=True,exist_ok=True)
        data=src.read_bytes()
        if data.startswith(b'NFIM'):
            w,h=uint(data,8),uint(data,12)
            frames=[bitmap(data[m.end()+4:m.end()+4+uint(data,m.end())],w,h)
                    for m in re.finditer(b'BMP0',data)]
            if key=='screen':
                pos=data.index(b'ANIM')+16
                times=[uint(data,pos+i*8+4) for i in range(len(frames))]
                frames[0].save(out/'screen.gif',save_all=True,append_images=frames[1:],duration=times,loop=0)
            else:
                frames[0].save(out/(key+'.png'))
        elif key=='screen':
            copyfile(src,out/'screen.gif')
        else:
            Image.open(src).save(out/(key+'.png'))
