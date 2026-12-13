"""Extract a separate RM-362 V 03.50 EJ set and compare it with the original EL run.

Extract the five files of the user-supplied archive into build/0350/ first.
"""
import json
from pathlib import Path
from shutil import copyfile
import content
import graphics
import typography

base=Path('build/0350').resolve()
files=sorted(base.glob('rm362__03.50.image_ej_*'))
assert [f.name.split('_')[-1] for f in files]==['blu','gre','pur']
content.OUTPUT=base/'content'
report={}
for file in files:
    info,hashes=content.extract(file)
    variant=file.name.split('.image_')[1]
    ref=Path('build/content')/variant.replace('ej_', 'el_')
    settings=(ref/'fs'/content.MENU).read_bytes()
    assert settings==(content.OUTPUT/variant/'fs'/content.MENU).read_bytes()
    report[variant]=info

typography.SOURCE=base/'rm362__03.50.ppm_ej'
typography.BUILD=base/'typography'
typography.ASSETS=base/'font'
typography.main()
graphics.extract(typography.unpack_flash(typography.SOURCE.read_bytes()),base/'graphics')

def index(folder):
    rows=[line.split('\t') for line in (folder/'index.tsv').read_text().splitlines()]
    return {row[2]:folder/(row[0]+'.png') for row in rows}

old=index(base/'graphics')
new=index(Path('build/graphics'))
common=old.keys() & new.keys()
changed=sorted(name for name in common if old[name].read_bytes()!=new[name].read_bytes())
report.update(shared_names=len(common),changed_first_frames=changed,only_0350=sorted(old.keys()-new.keys()))
(base/'comparison.json').write_text(json.dumps(report,indent=2))
print(f'{len(common)-len(changed)} identical first frames for {len(common)} shared names')
assets=Path('app/src/main/assets')
single=assets/'single'
single.mkdir(exist_ok=True)
for name in 'MESSAGING PHONEBOOK CALLS SETTINGS GALLERY MEDIA ORGANIZER APPLICATIONS SERVICE'.split():
    grid='QGN_MENU_GRID_'+('MESSAGE' if name=='MESSAGING' else name)
    assert grid in common and grid not in changed
    copyfile(old['QGN_MENU_SINGLE_'+name],single/(name+'.png'))
for f in typography.ASSETS.glob('*.ttf'):
    copyfile(f,assets/'font'/f.name)
for f in (content.OUTPUT/'ej_gre/icons').glob('*.png'):
    copyfile(f,assets/'icons'/f.name)
