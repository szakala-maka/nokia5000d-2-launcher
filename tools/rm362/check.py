"""Exercise the actual guest with a user-supplied, extracted update."""
import sys
import hashlib
import struct
from flash import Firmware
from layout import read_layouts
from machine import Machine
from raster import render, render_rgb565


def expect(mcu, bitmap):
    start = bitmap - 0x01000000
    width, pages = mcu[start:start+2]
    frame = bytearray(b"\xff" * 230400)
    for page in range(pages):
        for x in range(width):
            bits = mcu[start+2+page*width+x]
            for bit in range(8):
                col = 120 - width + 2*x
                row = 160 - pages*2 + 16*page + 2*bit
                color = bytes.fromhex("000000" if bits & 1<<bit else "00ffff")
                for yy in (row, row+1):
                    offset = (240*yy+col)*3
                    frame[offset:offset+6] = color*2
    return frame

def convert(t,i):
    r,g,b=t>>11,(t>>5)&63,t&31
    return bytes([r<<3|r>>2,g<<2|g>>4,b<<3|((t>>(2 if i%2 else 3))&7)])

def check(mcu, version, bitmaps):
    for mode in (1,2,5,6,7,8):
        if mode in bitmaps:
            expected=expect(mcu, bitmaps[mode])
        elif mode==8:
            expected=b''.join(c.to_bytes(3,'big')*25600 for c in (0xff0000,0xff00,0xff))
        else:
            expected=b'\xff'*230400
        actual = render(mcu) if mode==5 else render(mcu,mode)
        assert len(actual)==230400 and actual==expected
        print(version,mode,hashlib.sha256(actual).hexdigest())
    # Exercise all 65,536 possible source colors at both pixel positions.
    for parity in (0,1):
        words = [(i//2 + (i%2 ^ parity)*32768) % 65536 for i in range(76800)]
        pixels = struct.pack('>76800H',*words)
        actual = render_rgb565(mcu,pixels)
        expected = b''.join(convert(t,i) for i,t in enumerate(words))
        assert actual==expected
        print(version,'RGB565',parity,hashlib.sha256(actual).hexdigest())
    for func,args in [(render,(mcu,3)),(render,(mcu[:-1],)),(render_rgb565,(mcu,b''))]:
        try:func(*args)
        except ValueError:pass
        else:raise AssertionError('bad input accepted')

def validate(path):
    fw = Firmware.load(path)
    older = fw.version == "03.50"
    bitmaps = ({5:0x1930f54, 6:0x1930f8c, 7:0x1930f08} if older else
               {5:0x193dda0, 6:0x193ddd8, 7:0x193dd54})
    check(fw.mcu, fw.version, bitmaps)
    banks = read_layouts(fw.mcu)
    assert [sum(map(len,b.values())) for b in banks] == ([5526,5210] if older else [5640,5324])
    cell = banks[0][0x1281 if older else 0x6e]
    assert [z[2:] for z in cell] == [(0,0,74,61), (0,63,74,18), (44,2,28,28), (14,2,28,28)]
    for battery, mode in (("normal",1), ("test",5), ("local",6)):
        machine = Machine(fw, battery)
        machine.run(129)
        print(fw.version, battery, machine.report(), flush=True)
        assert machine.paused and machine.pc == machine.idle
        assert machine.reset is None and machine.irqs == 128
        assert machine.nor.programmed and machine.panel.on
        assert machine.cpu.mem_read(0x100519e,2) == fw.mcu[0x519e:0x51a0]
        assert machine.mailbox.sent >= 1
        # Fallback LCD driver positions the full-screen window at (2,1).
        # Diagnostic text uses direct addresses on top of that white window.
        assert machine.panel.origin == (2,1)
        full = render(fw.mcu, mode)
        shift = (240+2)*3
        assert machine.panel.pixels == full[shift:] + full[:shift]
        if battery == "normal":
            machine.run(4071)
            assert machine.panel.transfers == 12 and machine.reset is None
            expected = ("d5620d665dd5ff8b86e6ec1e5819ea4cbf7ffa805492dd780aea5b8c93f7287b" if older else
                        "faf3cf6156fe86b24ed661595999f63f019af4369d7ecd1ef34e1dfa9ff3942d")
            assert hashlib.sha256(machine.panel.pixels).hexdigest() == expected
            machine.press("Return")
            machine.run(320,180000)
            for key in ("Return", "F2", "Return", "Return"):
                machine.press(key)
                machine.run(20)
            assert machine.reset is None
            print(fw.version, "menu", hashlib.sha256(machine.panel.pixels).hexdigest(), flush=True)
        del machine
        import gc
        gc.collect()


if __name__ == "__main__":
    if len(sys.argv) < 2:
        raise SystemExit("Pass one or more extracted .mcusw paths")
    for arg in sys.argv[1:]:
        validate(arg)
