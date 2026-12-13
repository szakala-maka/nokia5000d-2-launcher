"""Extract named NFIM frames and MIDI tones from the RM-362 EL PPM."""
from pathlib import Path
import struct
import re
from PIL import Image

def unpack(b):
    pos=int.from_bytes(b[1:5],'big')+5
    out=bytearray()
    while pos<len(b):
        assert b[pos]==20
        size=int.from_bytes(b[pos+6:pos+9],'big')
        out.extend(b[pos+10:pos+10+size])
        pos+=10+size
    assert pos==len(b)
    return bytes(out)

# UCL NRV2B with byte-sized, MSB-first control words.
def nrv(data):
    src=iter(data)
    bits=0
    def bit():
        nonlocal bits
        if bits & 127:
            bits <<= 1
        else:
            bits = next(src)*2+1
        bits &= 511
        return bits >> 8
    out=bytearray()
    last=1
    while True:
        while bit(): out.append(next(src))
        off=1
        while True:
            off=off*2+bit()
            if bit(): break
        if off!=2:
            last=(off-3)*256+next(src)+1
            if last==1<<32: return bytes(out)
        length=bit()*2+bit()
        if length==0:
            length=1
            while True:
                length=length*2+bit()
                if bit(): break
            length+=2
        for _ in range(length+1+(last>0xd00)):
            out.append(out[-last])
            if len(out)>8192: raise ValueError('bad block')

def uint(data,i):
    return struct.unpack_from('>I',data,i)[0]

def bitmap(data,w,h):
    mode=data[:4]
    assert data[4:8]==b'UCLB'
    i=12
    raw=bytearray()
    expected=w*h*(4 if mode==b'ARGB' else 2)
    while len(raw)<expected:
        size=uint(data,i)
        block=data[i+4:i+4+size]
        decoded=nrv(block)
        limit=min(uint(data,8),expected-len(raw))
        # A few EJ blocks contain a single surplus byte. Each next tile
        # starts at a fresh scanline, so padding cannot shift its pixels.
        assert len(decoded) in (limit,limit+1), (len(decoded),limit,w,h)
        raw.extend(decoded[:limit])
        i+=4+size
    assert len(raw)==expected
    if mode==b'ARGB':
        return Image.frombytes('RGBA',(w,h),bytes(raw),'raw','ARGB')
    assert mode in (b'565 ',b'55X5')
    pixels=bytearray()
    for v, in struct.iter_unpack('>H',raw):
        green=(v>>5&63)*255//63 if mode==b'565 ' else (v>>6&31)*255//31
        pixels.extend(((v>>11)*255//31,green,(v&31)*255//31,255 if mode==b'565 ' or v&32 else 0))
    return Image.frombytes('RGBA',(w,h),bytes(pixels))

def extract(ppm,folder):
    folder.mkdir(exist_ok=True,parents=True)
    records=[]
    start=ppm.index(b'NFIM')
    count=uint(ppm,ppm.index(b'ANIM')+28)
    assert count in (1296,1261)
    offsets=[start+uint(ppm,start-12*i+4) for i in range(count,0,-1)]
    offsets.append(ppm.index(b'TONEversion')-24)
    num=0
    frames=0
    for index,(lo,hi) in enumerate(zip(offsets,offsets[1:])):
        data=ppm[lo:hi]
        if not data.startswith(b'NFIM0001'):
            (folder/f'legacy-{index}.dat').write_bytes(data)
            continue
        w,h=struct.unpack_from('>II',data,8)
        name=data[24:].split(b'\0')[0].decode('ascii')
        parts=list(re.finditer(b'BMP0',data))
        records.append(f'{num}\t{index}\t{name}\t{w}\t{h}\t{len(parts)}')
        for k,m in enumerate(parts):
            pos=m.end()
            im=bitmap(data[pos+4:pos+4+uint(data,pos)],w,h)
            im.save(folder/(str(num)+(f'-{k}' if k else '')+'.png'))
            frames+=1
        num+=1
    (folder/'index.tsv').write_text('\n'.join(records))
    tones=0
    for match in re.finditer(b'MThd',ppm):
        pos=match.start()
        end=pos+14
        for _ in range(int.from_bytes(ppm[pos+10:pos+12],'big')):
            assert ppm[end:end+4]==b'MTrk'
            end+=8+uint(ppm,end+4)
        (folder/f'{tones}.mid').write_bytes(ppm[pos:end])
        tones+=1
    print(num,'named images,',frames,'frames,',tones,'MIDI files')

if __name__=='__main__':
    extract(unpack(next(Path('.').glob('RM*/*.ppm_el')).read_bytes()),Path('build/graphics'))
