"""Experimental big-endian UPP8M model for the two pinned RM-362 updates.

Execution begins at the update's reset branch. Only the absent boot ROM
uses host returns. Hardware is partial, in particular the DSP is absent.
"""
from collections import Counter, deque
import re
import struct
import threading
import unicorn as u
import unicorn.arm_const as arm

from nor import Nor
from panel import Panel
from mdi import Mailbox

CTSI = 0x06010000
STATUS = (0xb8, 0xba, 0x100, 0x102, 0x104, 0x106, 0x108)
ADC = {1:512, 2:515, 6:460, 9:512, 10:512, 11:512, 12:800}
IDLE = {"03.50":0x012684cc, "05.45":0x01266acc}
POWER_WAIT = {"03.50":0x011075de, "05.45":0x01108b0e}
RESET = 0x01000100

# Nokia service schematic, rows 0..4 and columns 1..4. UIF lines are active low.
KEYS = {name:(row,col) for row,line in enumerate((
    ("Right","Return","F3","Left"), ("F2","Up","Down","F1"),
    ("3","6","9","#"), ("2","5","8","0"), ("1","4","7","*"),
)) for col,name in enumerate(line,1)}


class Machine:
    def __init__(self, firmware, battery="normal"):
        if not firmware.content or not firmware.ppm:
            raise ValueError("Boot needs the matching .ppm and .image files beside the MCU")
        self.cpu = cpu = u.Uc(u.UC_ARCH_ARM, u.UC_MODE_BIG_ENDIAN)
        # ARM926 is the available BE32 superset. The handset is ARM7TDMI.
        cpu.ctl_set_cpu_model(arm.UC_CPU_ARM_926)
        self.nor = Nor(firmware)
        self.nor.attach(cpu, firmware)
        self.panel = Panel()
        self.battery = battery
        self.samples = dict(ADC)
        self.samples[6] = {"normal":460, "test":135, "local":55}[battery]
        self.key = None
        self.gpio = [0, 0]
        self.chip = Counter()
        self.mailbox = Mailbox(cpu)
        self.idle = IDLE[firmware.version]
        self.power_wait = POWER_WAIT[firmware.version]
        self.logs = deque(maxlen=150)
        self.trace = bytearray()
        self.rom_calls = Counter()
        self.ticks = self.irqs = self.power_reads = 0
        self.system = self.cbus = self.adc = 0
        self.masks = [0]*7
        self.pending = [0]*7
        self.reset = None
        self.paused = False
        for base, size in (
            (0, 0x100000), (0x7f0000, 0x10000), (0x840000, 0x2000), (0x03000000, 0x400000),
            (0x03400000, 0x10000), (0x04000000, 0x1000000),
            (0x05000000, 0x10000), (0x05100000, 0x10000),
            (0x06000000, 0x200000), (0x07000000, 0x100000), (0x08000000, 0x100000),
        ):
            cpu.mem_map(base, size)
        cpu.mem_write(0, bytes.fromhex("e59ff018")*8)
        cpu.mem_write(CTSI+0x114, b"\x00\x1f")
        cpu.reg_write(arm.UC_ARM_REG_PC, RESET)
        cpu.hook_add(u.UC_HOOK_MEM_WRITE, self.panel.write, begin=0x3400000, end=0x340ffff)
        cpu.hook_add(u.UC_HOOK_MEM_WRITE, self._osmo, begin=0x4000000, end=0x4ffffff)
        cpu.hook_add(u.UC_HOOK_MEM_WRITE | u.UC_HOOK_MEM_READ, self._port,
                     begin=0x6008000, end=CTSI+0x42a)
        cpu.hook_add(u.UC_HOOK_CODE, self._rom, begin=0x840000, end=0x841fff)
        cpu.hook_add(u.UC_HOOK_CODE, self._idle, begin=self.idle, end=self.idle)
        cpu.hook_add(u.UC_HOOK_CODE, self._idle, begin=self.power_wait, end=self.power_wait)
        cpu.hook_add(u.UC_HOOK_MEM_INVALID, self._fault)

    @property
    def pc(self):
        return self.cpu.reg_read(arm.UC_ARM_REG_PC)

    def _fault(self, cpu, kind, addr, size, value, _):
        self.logs.append(f"Bus fault {kind} at {addr:08X}, PC {self.pc:08X}")
        return False

    def _rom(self, cpu, addr, size, _):
        slot = addr-0x840000
        self.rom_calls[slot] += 1
        if slot == 0:
            dst, src, count = [cpu.reg_read(arm.UC_ARM_REG_R0+i) for i in range(3)]
            if count > 65536:
                raise RuntimeError("Unexpected boot ROM copy size")
            cpu.mem_write(dst, bytes(cpu.mem_read(src, count)))
        elif slot == 0x1c:
            cpu.reg_write(arm.UC_ARM_REG_R0, 0x90)
        elif slot == 0x26:
            # 05.45 compares the returned revision against 0x600.
            cpu.reg_write(arm.UC_ARM_REG_R0, 0x611)
        elif slot not in (0xe, 0x10, 0x12, 0x14, 0x16, 0x1a, 0x1e):
            raise RuntimeError(f"Unknown ROM service {slot:#x}")
        cpu.reg_write(arm.UC_ARM_REG_PC, cpu.reg_read(arm.UC_ARM_REG_LR))

    def _osmo(self, cpu, kind, addr, size, value, _):
        if addr != 0x04fd0000:
            if len(self.trace) < 1024:
                self.trace.extend(value.to_bytes(size, "big"))
            return
        if self.trace[:1] in (b"\xc0", b"\xc6"):
            msg, _, params = self.trace[1:].partition(b"\0")
            line = msg.decode("ascii", "replace")
            if len(params) % 4 == 0 and params:
                args = tuple(x for x, in struct.iter_unpack(">I", params))
                for arg in args:
                    line = re.sub("%[duxX]", lambda m: format(arg, "x" if m[0][-1] in "xX" else "d"),
                                  line, count=1)
            self.logs.append(line)
        self.trace.clear()

    def _half(self, offset):
        return int.from_bytes(self.cpu.mem_read(CTSI+offset, 2), "big")

    def _write(self, cpu, off, value):
        if off == 0:
            self.reset = value
            self.logs.append(f"CTSI reset request 0x{value:04X} at PC {self.pc:08X}")
            cpu.emu_stop()
        elif off == 2:
            self.system |= value & 0x78
        elif 8 <= off <= 0x22:
            group = (off-8)//4
            if off & 2:
                self.masks[group] |= value
            else:
                self.masks[group] &= ~value
                if group == 2 and value & 4:
                    self.pending[2] &= ~4
        elif off in STATUS:
            self.pending[STATUS.index(off)] &= ~value
        elif off == 0x422:
            self.cbus = value
            if value == 0x13f:
                self.power_reads += 1
            if value & 0x100:
                # UEM-family ID, ADC and active-low power key are estimates.
                # SIM switch (bit 2) closed with no card answering. The guest
                # performs its own two activation attempts and reports no SIM.
                data = {0x120:0x1130, 0x136:self.chip[0x36], 0x13a:self.samples.get(self.adc, 0),
                        0x13f:6 if self.power_reads > 3 else 4}.get(value, 0)
                cpu.mem_write(CTSI+0x424, data.to_bytes(4, "big"))
        elif off == 0x426 and self.cbus & 0x200:
            self.chip[self.cbus & 255] = value
            if self.cbus == 0x239:
                self.adc = value >> 12
        elif off in (0x202,0x204,0x206,0x208):
            bank = (off-0x202)//4
            if off & 2:
                self.gpio[bank] |= value
            else:
                self.gpio[bank] &= ~value

    def _pins(self, bank):
        # Switchable UEM audio and SIM loopbacks. GENIO16 drives GENIO17
        # through a gate controlled by GENIO18 during the SIM test.
        pins = self.gpio[bank]
        if bank == 0 and self.chip[0x49] & 8:
            pins = (pins & ~2) | ((pins & 1) << 1)
        if self.chip[0x2c] & 0x20:
            if bank == 0:
                pins = (pins & ~128) | ((pins & 64) << 1)
            elif pins & 4:
                pins = (pins & ~2) | ((pins & 1) << 1)
        return pins

    def _port(self, cpu, kind, addr, size, value, _):
        off = addr-CTSI
        if kind == u.UC_MEM_WRITE:
            self._write(cpu, off, value)
            return
        if off in (0x400,0x40c):
            # The guest checks both directions of the switch matrix.
            data = 0x1f
            if self.key:
                row, col = KEYS[self.key]
                data &= ~(1 << (row if off == 0x40c else col))
            self.pending[2] &= ~4
        elif off == 0x21e and self._half(0x21c) & 512:
            data = self._half(off)
            data = (data & ~64) | ((data & 128) >> 1)
        elif off in (0x20a, 0x20c):
            data = self._pins((off-0x20a)//2)
        elif off in STATUS:
            data = self.pending[STATUS.index(off)]
        elif 8 <= off <= 0x22 and off & 2:
            data = self.masks[(off-8)//4]
        elif off in (0x112, 0x116):
            # Leave time for the firmware's stable double-read sequence.
            self.ticks += 1
            count, phase = divmod(self.ticks//11, 1+self._half(0x114))
            data = phase if off == 0x112 else count & 0xffff
        elif addr in (0x6008000, 0x6009000, 0x600a000):
            data = self._half(off) | 1
        else:
            data = {0:0x21, 2:self.system, 0x422:0x400, 0x42a:7, -0x5000:0x3160}.get(off)
        if data is not None:
            cpu.mem_write(addr, data.to_bytes(size, "big"))

    def _idle(self, cpu, addr, size, _):
        if addr == self.power_wait and cpu.mem_read(cpu.reg_read(arm.UC_ARM_REG_R0),1) != b"\xff":
            return
        self.paused = True
        cpu.emu_stop()

    def _interrupt(self):
        # Deliver timer 2 by advancing to the next compare at OS idle.
        # Save state as ARM exception entry does. The guest vector, dispatcher,
        # timer callback and exception return all run from guest memory.
        cpu = self.cpu
        cpsr = cpu.reg_read(arm.UC_ARM_REG_CPSR)
        if cpsr & 0x80 or not self.masks[2] & 0x80 or self._half(0x26):
            raise RuntimeError("Timer interrupt masked at idle")
        div = 1+self._half(0x114)
        compare = self._half(0x118)
        self.ticks = (compare*div + 1)*11
        if self.masks[2] & 1:
            self.pending[2] |= 1
        if self.pc == self.idle:
            self.pending[2] |= 0x80
            self.mailbox.service(self)
        cpu.reg_write(arm.UC_ARM_REG_CPSR, (cpsr & ~0x3f) | 0x92)
        cpu.reg_write(arm.UC_ARM_REG_SPSR, cpsr)
        cpu.reg_write(arm.UC_ARM_REG_LR, self.pc+4)
        self.paused = False
        self.irqs += 1
        return 0x18

    def run(self, events=1, timeout_ms=90000):
        """Resume for a bounded number of idle events, or until a guest reset."""
        # A separate Unicorn timeout thread for every single IRQ causes a
        # full Windows scheduling delay per event. Bound the batch instead.
        expired = threading.Event()
        def stop():
            expired.set()
            self.cpu.emu_stop()
        timer = threading.Timer(timeout_ms/1000, stop)
        timer.daemon = True
        timer.start()
        try:
            self._run(events, expired)
        finally:
            timer.cancel()
            timer.join()
        if expired.is_set():
            raise TimeoutError(f"CPU time limit at {self.pc:08X}. Start a fresh boot.")

    def _run(self, events, expired):
        for _ in range(events):
            if self.reset is not None or expired.is_set():
                break
            if self.paused:
                start = self._interrupt()
            else:
                start = self.pc | int(bool(self.cpu.reg_read(arm.UC_ARM_REG_CPSR) & 32))
            self.cpu.emu_start(start, 0xffffffff)
            if self.paused or self.reset is not None:
                # The last window need not be followed by another command.
                self.panel.commit()
            if not self.paused:
                break

    def press(self, name, hold=8):
        """Close one switch, let the guest debounce it, then release."""
        if name not in KEYS or not self.paused or self.reset is not None:
            raise ValueError("Choose a keypad key on a paused machine")
        if not self.masks[2] & 4:
            raise ValueError("Keypad interrupt is masked. Resume and try again.")
        self.key = name
        self.pending[2] |= 4
        try:
            self.run(hold)
        finally:
            self.key = None
        self.run(8)

    def report(self):
        return dict(pc=f"{self.pc:08X}", reset=self.reset, timer_irqs=self.irqs,
                    idle=self.paused, lcd_on=self.panel.on, lcd_bytes=self.panel.data_bytes,
                    transfers=self.panel.transfers, origin=self.panel.origin,
                    erased=self.nor.erased, programmed=self.nor.programmed,
                    battery=self.battery, mdi_sent=self.mailbox.sent,
                    mdi_requests=dict(self.mailbox.requests),
                    rom_calls=dict(self.rom_calls), logs=list(self.logs))
