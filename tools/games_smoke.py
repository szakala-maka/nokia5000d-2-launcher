"""Exercise the three bundled games from standby. Use a dedicated test emulator."""
from smoke import adb, keys, shot
from PIL import ImageChops
import time

def foreground():
    return adb('shell','dumpsys window | grep mCurrentFocus').decode()

for n,name in enumerate(['gammon','bloxx','snake'],1):
    adb('shell','am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home; sleep 2')
    assert '.Home' in foreground()
    # The first row of the original Games folder is a Nokia.com bookmark.
    keys('23','KEYCODE_8','KEYCODE_1','KEYCODE_'+str(n+1))
    time.sleep(3)
    focus=foreground()
    print(name,focus,flush=True)
    if 'JmeActivity' not in focus:
        shot(name+'-error')
        raise AssertionError(name)
    before=shot(name+'-start',3)
    keys('23')
    after=shot(name+'-select',3)
    keys('20','23')
    shot(name+'-action',2)
    assert 'JmeActivity' in foreground(),name
    print(name,'frame changed',bool(ImageChops.difference(before,after).getbbox()))
    if name=='snake':
        keys('BACK')
        time.sleep(1)
        assert 'JmeActivity' in foreground(), 'Short Back exited the host'
        adb('shell','input keyevent --longpress BACK')
    else:
        keys('ESCAPE')
    time.sleep(2)
    assert '.Home' in foreground(),name
