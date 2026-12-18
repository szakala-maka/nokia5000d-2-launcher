"""Pair original 03.50 LCDs with applications_smoke and games_smoke captures."""
from pathlib import Path
from PIL import Image, ImageChops

pairs = {
    'startup': ('startup22/startup', 'apps22-startup'),
    'applications': ('apps22/reference/root', 'apps22-root'),
    'game-options': ('suite22/replay/games-backgammon-options', 'apps22-game-options'),
    'games': ('suite22/replay/games-backgammon', 'apps22-game'),
    'details': ('suite22/replay/games-backgammon-1', 'apps22-page1'),
    'network': ('suite22/replay/games-backgammon-network', 'apps22-network'),
    'backgammon': ('launch22/gammon/settled', 'gammon-select'),
    'snake': ('game22/main', 'snake-select'),
}
for name,(original,android) in pairs.items():
    ref=Image.open('build/'+original+'.png').convert('RGB')
    lcd=Image.open('build/screens/'+android+'.png').convert('RGB').resize((240,320),Image.Resampling.NEAREST)
    pair=Image.new('RGB',(484,320),'#ebebeb')
    pair.paste(ref)
    pair.paste(lcd,(244,0))
    diff=ImageChops.difference(ref,lcd)
    # Exclude dynamic radio, charge and clock. Android Apps adds a third
    # root entry and changes the scroll thumb.
    box=(0,0,240,320) if name=='startup' else (0,24,224,168) if name=='applications' else (0,24,240,320)
    red,green,blue=diff.crop(box).split()
    errors=sum(ImageChops.lighter(red,ImageChops.lighter(green,blue)).histogram()[41:])
    print(name,box,errors,'pixels with channel error above 40')
    if name=='startup':
        assert diff.getbbox() is None
    else:
        assert errors <= (50 if name in ('backgammon','snake','details') else 600), name
    pair.save(Path('docs/screens')/('compare-app-'+name+'.png'))
