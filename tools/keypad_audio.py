"""Short synthesized keypad and end-of-list tones. No audio from a handset."""
import math
import struct
import wave
from pathlib import Path

root=Path("app/src/main/res/raw")
root.mkdir(parents=True,exist_ok=True)
rate=44100
for name,hz,ms in [("keypad",1050,49),("list_end",700,93)]:
    count=int(rate*ms/1000)
    with wave.open(str(root/(name+".wav")),"wb") as wav:
        wav.setparams((1,2,rate,0,"NONE","not compressed"))
        for i in range(count):
            envelope=min(1,i/88,(count-i)/300)
            phase=math.tau*i*hz/rate
            sample=envelope*(math.sin(phase)+.12*math.sin(3*phase))
            wav.writeframesraw(struct.pack("<h",round(23000*sample)))
