"""Windows workbench for RM-362 boot, isolated LCD calls and layout inspection."""
import argparse
from hashlib import sha256
import json
from pathlib import Path
import queue
import threading
import tkinter as tk
from tkinter import ttk, filedialog, messagebox

from flash import Firmware
from layout import read_layouts
from machine import Machine, KEYS
from raster import render

MODES = {"Test mode":5, "Local mode":6, "Contact service":7, "RGB bars":8}
FRAMES = {"03.50":0x75, "05.45":0x62d}


def advance(machine, update, events):
    while events:
        if machine.reset is not None:
            break
        count = min(events, 64 if 128 <= machine.irqs < 4000 else 8)
        machine.run(count)
        events -= count
        update(machine.report(), bytes(machine.panel.pixels))
    return machine.report()


def execute(fw, update, battery="normal"):
    return advance(Machine(fw, battery), update, 4200 if battery == "normal" else 129)


def summary(fw):
    return {"firmware":fw.version, "variant":fw.variant, "ppm_bytes":len(fw.ppm),
            "content_bytes":len(fw.content), "decoded_sha256":sha256(fw.mcu).hexdigest()}


class Workbench:
    def __init__(self, root, path=None, variant="blu"):
        self.root = root
        root.title("RM-362  /  Firmware workbench")
        root.minsize(820, 600)
        root.geometry("920x660")
        root.configure(background="#eef1f5")
        self.tasks = queue.Queue()
        self.machine = self.fw = self.banks = self.image = self.boot_frame = None
        self.report = {}
        self.busy = False
        header = tk.Frame(root, bg="#172844", padx=20, pady=14)
        header.pack(fill="x")
        tk.Label(header, text="Nokia 5000   /   RM-362", fg="white", bg="#172844",
                 font=("Segoe UI", 15, "bold")).pack(side="left")
        tk.Label(header, text="ARM firmware emulator     •     Development build",
                 fg="#c8d6ed", bg="#172844", font=("Segoe UI", 10)).pack(side="right")
        bar = ttk.Frame(root, padding=(16,12))
        bar.pack(fill="x")
        self.variant = ttk.Combobox(bar, state="readonly", width=6, values=("blu","gre","pur","black"))
        self.variant.set(variant)
        self.variant.pack(side="left", padx=(0,8))
        ttk.Button(bar, text="Open .mcusw…", command=self.choose).pack(side="left")
        self.identity = tk.StringVar(value="Select an extracted 03.50 or 05.45 update")
        ttk.Label(bar, textvariable=self.identity).pack(side="left", padx=12)
        self.boot = ttk.Button(bar, text="Cold boot", command=self.start)
        self.boot.pack(side="right")
        self.battery = ttk.Combobox(bar, state="readonly", width=10, values=("normal","local","test"))
        self.battery.current(0)
        self.battery.pack(side="right",padx=6)
        ttk.Label(bar, text="Battery ID").pack(side="right")
        main = ttk.Frame(root, padding=(16,0,16,10))
        main.pack(fill="both", expand=True)
        left = ttk.Frame(main)
        left.pack(side="left", anchor="n", padx=(0,18))
        self.view = tk.Canvas(left, width=240, height=320, highlightthickness=0, bg="#080c12")
        self.view.pack(pady=(5,7))
        self.caption = tk.StringVar(value="LCD off   ·   240 × 320")
        ttk.Label(left, textvariable=self.caption).pack()
        ttk.Button(left, text="Save displayed image…", command=self.save_image).pack(pady=8)
        self.tabs = ttk.Notebook(main)
        self.tabs.pack(fill="both", expand=True)
        self.console, self.test, self.layout = [ttk.Frame(self.tabs, padding=10) for _ in range(3)]
        for tab, label in zip((self.console,self.test,self.layout), ("Boot trace","LCD diagnostics","Layout tables")):
            self.tabs.add(tab, text=label)
        self.tabs.bind("<<NotebookTabChanged>>", self.changed)
        self.state = tk.StringVar(value="Waiting for firmware")
        ttk.Label(self.console, textvariable=self.state, font=("Consolas",10)).pack(anchor="w")
        self.hint = ttk.Label(self.console, justify="left", text=(
            "Enter   Select      F1   Left softkey      F2 / Backspace   Right softkey\n"
            "Arrows   Navigate      0-9   Dial      * / #   Symbols      Space   Advance"))
        self.hint.pack(anchor="w", pady=(8,0))
        root.bind("<KeyPress>", self.on_key)
        self.log = tk.Text(self.console, font=("Consolas",10), width=35, height=10,
                           wrap="word", borderwidth=0, padx=10, pady=8, state="disabled")
        self.log.pack(fill="both", expand=True, pady=8)
        actions = ttk.Frame(self.console)
        actions.pack(fill="x")
        self.resume = ttk.Button(actions, text="Advance 40 events", command=self.more, state="disabled")
        self.resume.pack(side="left")
        ttk.Button(actions, text="Save boot report…", command=self.save_report).pack(side="right")
        ttk.Label(self.test, wraplength=355, text="Run the original LCD routine in a separate CPU instance. "
                  "These diagnostics are selected here and do not occur during normal boot.").pack(anchor="w", pady=12)
        for label, mode in MODES.items():
            ttk.Button(self.test, text=label, command=lambda m=mode: self.diagnostic(m)).pack(fill="x", pady=4)
        ttk.Button(self.layout, text="Run layout routines", command=self.measure).pack(anchor="w")
        controls = ttk.Frame(self.layout)
        controls.pack(fill="x", pady=8)
        self.bank = ttk.Combobox(controls, state="readonly", values=("Bank 0","Bank 1"), width=9)
        self.bank.current(0)
        self.bank.pack(side="left")
        self.template = ttk.Combobox(controls, state="readonly", width=12)
        self.template.pack(side="left", padx=6)
        self.bank.bind("<<ComboboxSelected>>", self.populate)
        self.template.bind("<<ComboboxSelected>>", self.draw)
        ttk.Button(controls, text="Export JSON…", command=self.export).pack(side="right")
        cols = ("Zone","Slot","X","Y","Width","Height")
        self.rows = ttk.Treeview(self.layout, columns=cols, show="headings", height=7, selectmode="browse")
        for col in cols:
            self.rows.column(col, width=56, anchor="center")
            self.rows.heading(col, text=col)
        scroll = ttk.Scrollbar(self.layout, command=self.rows.yview)
        scroll.pack(side="right",fill="y")
        self.rows.configure(yscrollcommand=scroll.set)
        self.rows.pack(fill="both",expand=True)
        self.rows.bind("<<TreeviewSelect>>", self.highlight)
        self.status = tk.StringVar(value="Open the matching MCU, PPM and content set. Use normal battery for the phone UI.")
        ttk.Label(root, textvariable=self.status, padding=(16,8)).pack(fill="x")
        self.poll()
        if path:
            self.load(path)

    def choose(self):
        if not self.busy:
            path = filedialog.askopenfilename(filetypes=[("Nokia MCU","*.mcusw")])
            if path:
                self.load(path)

    def load(self, path):
        variant = self.variant.get()
        self.launch("Loading and verifying the MCU…", lambda: Firmware.load(path,variant), self.loaded)

    def loaded(self, fw):
        self.fw = fw
        self.machine = self.banks = self.boot_frame = None
        self.report = {}
        self.template.set("")
        self.rows.delete(*self.rows.get_children())
        self.identity.set(f"V {fw.version}   /   {fw.variant}   /   PPM {'OK' if fw.ppm else 'missing'}   /   FAT {'loaded' if fw.content else 'missing'}")
        self.tabs.select(self.console)
        self.clear()
        self.state.set("Ready")
        self.console_text("Cold boot starts at 01000100.\n\nBattery ID selects the simulated battery sense reading. "
                          "Use normal for the phone UI. Wait for the SIM prompt, then press Enter. The LCD may take a minute to update.")
        self.status.set("MCU verified. Choose Cold boot or an isolated routine.")

    def launch(self, label, action, callback):
        if self.busy:
            return
        self.busy = True
        self.status.set(label)
        self.variant.configure(state="disabled")
        self.battery.configure(state="disabled")
        self.resume.configure(state="disabled")
        def run():
            try:
                self.tasks.put((callback,action(),True))
            except Exception as exc:
                self.tasks.put((self.error,str(exc),True))
        threading.Thread(target=run, daemon=True).start()

    def poll(self):
        try:
            while True:
                callback, result, finished = self.tasks.get_nowait()
                if finished:
                    self.busy = False
                    self.variant.configure(state="readonly")
                    self.battery.configure(state="readonly")
                    if self.machine and self.machine.paused and self.machine.reset is None:
                        self.resume.configure(state="normal")
                callback(result)
        except queue.Empty:
            pass
        self.root.after(70,self.poll)

    def error(self, msg):
        self.status.set("Stopped")
        messagebox.showerror("RM-362",msg)

    def ready(self):
        if not self.fw:
            self.status.set("Open an extracted .mcusw file first.")
        return self.fw and not self.busy

    def start(self):
        if self.ready():
            self.tabs.select(self.console)
            self.clear()
            self.boot_frame = None
            self.report = {}
            self.console_text("ARM reset vector 01000100\nStarting with a fresh, volatile flash copy…")
            self.state.set("Running")
            self.machine = None
            battery = self.battery.get()
            def boot():
                self.machine = Machine(self.fw, battery)
                return self.advance(4200 if battery == "normal" else 129)
            self.launch("Executing firmware...", boot, self.finish)

    def advance(self, count):
        def update(report, frame):
            self.tasks.put((self.progress,(report,frame),False))
        try:
            return advance(self.machine, update, count)
        except Exception:
            self.machine = None
            raise

    def more(self):
        if self.ready() and self.machine and self.machine.reset is None:
            self.launch("Continuing firmware...", lambda:self.advance(40), self.finish)

    def on_key(self, event):
        if self.tabs.index("current") or not self.machine or self.machine.reset is not None:
            return
        key = {"BackSpace":"F2", "KP_Enter":"Return", "asterisk":"*", "numbersign":"#",
               "KP_Multiply":"*", "KP_Add":"#"}.get(event.keysym,event.keysym)
        if key.startswith("KP_"):
            key = key[3:]
        if key not in KEYS and key != "space":
            return
        if not self.busy:
            if key == "space":
                self.more()
            else:
                self.send(key)
        return "break"

    def send(self, key):
        if not self.ready() or not self.machine or self.machine.reset is not None:
            return
        if not self.machine.masks[2] & 4:
            self.status.set("Keypad busy. Press Space to advance.")
            return
        def step():
            try:
                self.machine.press(key)
                # Allow the startup animation and flash setup to finish.
                first = self.machine.battery == "normal" and self.machine.irqs < 4250
                return self.advance(320 if first and key == "Return" else 20)
            except Exception:
                self.machine = None
                raise
        self.launch("Sending " + key + " to the keypad...", step, self.finish)

    def console_text(self, text):
        self.log.configure(state="normal")
        self.log.delete("1.0","end")
        self.log.insert("end",text)
        self.log.see("end")
        self.log.configure(state="disabled")

    def progress(self, result):
        self.report, self.boot_frame = result
        r = self.report
        self.state.set(f"PC {r['pc']}    Timer IRQs {r['timer_irqs']}    LCD bytes {r['lcd_bytes']:,}")
        self.console_text("\n".join(r["logs"])+f"\n\nVolatile NOR    {r['programmed']:,} bytes programmed")
        if self.tabs.index("current")==0:
            self.show(self.boot_frame, "Boot LCD   ·   240 × 320")

    def finish(self, report):
        self.view.focus_set()
        self.status.set("Guest requested reset. Trace retained." if report["reset"] is not None
                        else f"Paused after {report['timer_irqs']:,} interrupts. " +
                        ("Ready for keyboard input. Press Space to advance time." if report["battery"] == "normal"
                         else "The LCD shows the last transfer from this boot."))

    def clear(self):
        self.image = None
        self.view.delete("all")
        self.caption.set("LCD off   ·   240 × 320")

    def changed(self, event):
        self.clear()
        if self.tabs.index("current")==0 and self.boot_frame:
            self.show(self.boot_frame,"Boot LCD   ·   240 × 320")
        elif self.tabs.index("current")==2:
            self.draw()

    def show(self, pixels, caption):
        self.clear()
        self.image = tk.PhotoImage(data=b"P6\n240 320\n255\n"+pixels, format="PPM")
        self.view.create_image(0,0,image=self.image,anchor="nw")
        self.caption.set(caption)

    def diagnostic(self, mode):
        if self.ready():
            def done(frame):
                self.tabs.select(self.test)
                self.show(frame, f"Isolated LCD call   ·   {mode}")
                self.status.set("LCD routine returned. Image contains the firmware’s pixel writes.")
            self.launch("Executing LCD routine…", lambda:render(self.fw.mcu, mode),done)

    def measure(self):
        if self.ready():
            def measured(banks):
                self.banks = banks
                self.tabs.select(self.layout)
                self.populate()
                total = sum(len(row) for bank in banks for row in bank.values())
                self.status.set(f"{total:,} rectangles match the independent decoder. Outlines are a host visualization.")
            self.launch("Executing and checking both layout banks…",lambda:read_layouts(self.fw.mcu),measured)

    def populate(self, event=None):
        if self.banks:
            bank = self.banks[self.bank.current()]
            self.template.configure(values=[f"0x{k:04X}" for k in bank])
            frame = FRAMES[self.fw.version]
            self.template.set(f"0x{(frame if frame in bank else next(iter(bank))):04X}")
            self.draw()

    def draw(self, event=None):
        if not self.banks or not self.template.get():
            return
        self.clear()
        self.caption.set("Zone outlines   ·   Host drawing")
        self.rows.delete(*self.rows.get_children())
        for i,row in enumerate(self.banks[self.bank.current()][int(self.template.get(),16)]):
            zone, slot, x, y, w, h = row
            self.rows.insert("", "end", iid=str(i), values=(f"{zone:04X}",slot,x,y,w,h))
            if w and h:
                self.view.create_rectangle(x,y,x+w-1,y+h-1,outline="#648ba4",tags=("zone",str(i)+"z"))

    def highlight(self, event):
        self.view.itemconfigure("zone", outline="#648ba4",width=1)
        for i in self.rows.selection():
            self.view.tag_raise(i+"z")
            self.view.itemconfigure(i+"z", outline="#ffcb4b",width=2)

    def save_image(self):
        if self.image:
            name = filedialog.asksaveasfilename(defaultextension=".png",filetypes=[("PNG","*.png")])
            if name:
                self.image.write(name,format="png")
        else:
            self.status.set("Choose a boot LCD or diagnostic frame to save.")

    def save_report(self):
        if self.report:
            self.save_json(summary(self.fw) | self.report)

    def export(self):
        if self.banks:
            self.save_json(summary(self.fw) | {"banks":self.banks})

    def save_json(self, data):
        name = filedialog.asksaveasfilename(defaultextension=".json", filetypes=[("JSON","*.json")])
        if name:
            Path(name).write_text(json.dumps(data,indent=2),encoding="utf-8")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("image", nargs="?")
    parser.add_argument("--variant", default="blu", choices=("blu","gre","pur","black"))
    parser.add_argument("--battery", default="normal", choices=("normal","local","test"))
    parser.add_argument("--verify", type=Path, help="Write boot, diagnostic and layout checks to JSON")
    args = parser.parse_args()
    if args.verify:
        if not args.image or args.verify.suffix.lower() != ".json":
            raise ValueError("Provide .mcusw file and --verify report.json")
        fw = Firmware.load(args.image,args.variant)
        report = summary(fw)
        report.update(execute(fw, lambda *_:None, args.battery))
        report["diagnostics"] = {name:sha256(render(fw.mcu,m)).hexdigest() for name,m in MODES.items()}
        report["zones"] = [sum(map(len,b.values())) for b in read_layouts(fw.mcu)]
        args.verify.write_text(json.dumps(report,indent=2), encoding="utf-8")
    else:
        root = tk.Tk()
        app = Workbench(root,args.image,args.variant)
        app.battery.set(args.battery)
        root.mainloop()


if __name__ == "__main__":
    main()
