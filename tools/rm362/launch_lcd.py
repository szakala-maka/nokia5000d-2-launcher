"""Sample original application opening screens on the offline 03.50 handset."""
import argparse
from pathlib import Path
from PIL import Image
from call_lcd import CallLab

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("name",choices=["gammon","bloxx","snake","converter","download","opera"])
    parser.add_argument("--events",type=int,default=300)
    args=parser.parse_args()
    names=["gammon","bloxx","snake","converter","download","opera"]
    index=names.index(args.name)
    lab=CallLab("build/0350/rm362__03.50.mcusw",Path("build/launch22")/args.name)
    lab.boot()
    lab.press("Return","Down","Return")
    if index>=3:lab.press("Down")
    lab.capture("apps")
    machine=lab.machine
    panel=machine.panel
    commit=panel.commit
    seq=0
    prev=None
    def snap():
        nonlocal seq,prev
        n=panel.transfers
        commit()
        if n==panel.transfers or prev==panel.pixels: return
        prev=bytes(panel.pixels)
        if seq<120:
            print(seq,machine.irqs,panel.cols,panel.rows,flush=True)
            Image.frombytes("RGB",(240,320),prev).save(lab.output/f"frame-{seq:03}.png")
        seq+=1
    panel.commit=snap
    lab.press("Return")
    lab.capture("folder")
    lab.press(*(["Down"]*(1+index%3)))
    lab.capture("selected")
    print("open",machine.irqs,flush=True)
    lab.press("Return")
    lab.capture("opening")
    machine.run(args.events)
    lab.capture("settled")

if __name__=="__main__":
    main()
