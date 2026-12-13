"""Stage the EJ scrollbar, folder progress frames and theme popup images."""
from pathlib import Path
from shutil import copyfile
from xml.etree import ElementTree
from graphics import bitmap, uint

base=Path('build/0350')
assets=Path('app/src/main/assets')
for i in [22,23,24,25,26,522,701]:
    for f in (base/'graphics').glob(f'{i}*.png'):
        if f.stem.split('-')[0]==str(i):
            copyfile(f,assets/'art'/f.name)
for folder in (base/'content/ej_gre/themes').iterdir():
    node=ElementTree.parse(folder/'theme_descriptor.xml').find('background')
    if not node.get('note_bg'):
        continue
    data=(folder/node.get('note_bg')).read_bytes()
    i=data.index(b'BMP0')+4
    bitmap(data[i+4:i+4+uint(data,i)],uint(data,8),uint(data,12)).save(
        assets/'themes'/folder.name.rstrip('2')/'popup.png')
