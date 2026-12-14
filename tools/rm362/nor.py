"""Volatile Intel-command-set NOR. The two bus windows share the data partition."""

from flash import BASE, CONTENT, PPM

SIZE = 32 << 20
ALIAS = 0x08000000
BLOCK = 128 << 10


class Nor:
    def __init__(self, firmware):
        self.data = bytearray(b"\xff") * SIZE
        for offset, blob in ((0, firmware.raw), (PPM-BASE, firmware.ppm), (CONTENT-BASE, firmware.content)):
            self.data[offset:offset+len(blob)] = blob
        self.mode = "array"
        self.pending = None
        self.buffer = []
        self.remaining = 0
        self.programmed = self.erased = 0

    def read(self, cpu, offset, size, base):
        pos = base + offset
        if self.mode == "id":
            word = {0:0x20, 2:0x882c}.get(pos & 0xfffe, 0)
            if size == 1:
                return word & 255 if pos & 1 else word >> 8
            return int.from_bytes(word.to_bytes(size,"big"),"little")
        if self.mode == "status":
            return 0x80 << (8*(size-1))
        return int.from_bytes(self.data[pos:pos+size], "little")

    def write(self, cpu, offset, size, value, base):
        pos = base + offset
        # Unicorn MMIO callbacks use little-endian bus words, even in BE32 mode.
        value = int.from_bytes(value.to_bytes(size,"little"),"big")
        if self.remaining:
            self.buffer.append((pos, value.to_bytes(size, "big")))
            self.remaining -= 1
            if not self.remaining:
                self.pending = "confirm"
            return
        command, self.pending = self.pending, None
        if command == "count":
            if value > 255:
                raise ValueError(f"Unexpected NOR count {value}")
            self.remaining = value+1
        elif command == "confirm" and value == 0xd0:
            for start, data in self.buffer:
                self.program(start, data)
            self.buffer.clear()
            self.mode = "status"
        elif command == "program":
            self.program(pos, value.to_bytes(size, "big"))
            self.mode = "status"
        elif command == "erase" and value == 0xd0:
            start = pos & -BLOCK
            self.data[start:start+BLOCK] = b"\xff"*BLOCK
            self.erased += 1
            self.mode = "status"
        elif command == "config":
            # Block locks and the burst-read configuration do not persist.
            self.mode = "array"
        elif value in (0xff, 0xf0):
            self.mode = "array"
        elif value == 0x90:
            self.mode = "id"
        elif value in (0x50, 0x70):
            self.mode = "status"
        elif value == 0x60:
            self.pending = "config"
        elif value == 0x20:
            self.pending = "erase"
        elif value in (0x10,0x40):
            self.pending = "program"
        elif value == 0xe8:
            self.mode = "status"
            self.pending = "count"
        else:
            raise ValueError(f"Unmodelled NOR command {value:#x} at {pos+BASE:#x}")

    def program(self, pos, data):
        for i, value in enumerate(data):
            self.data[pos+i] &= value
        self.programmed += len(data)

    def attach(self, cpu, firmware):
        # The instruction window sees descrambled bytes. The raw alias sees
        # the update's physical words. Program/erase commands affect RAM only.
        split = CONTENT-BASE
        cpu.mem_map(BASE, split)
        cpu.mem_write(BASE, bytes(self.data[:split]))
        cpu.mem_write(BASE, firmware.mcu)
        # The MCU configures burst reads by writing 60h,03h at 0100519E.
        # This page is DSP data. Route the bus cycles to the command decoder
        # without leaving the command words in the executable flash view.
        def read_dsp(cpu, offset, size, base):
            start = base + offset
            return int.from_bytes(firmware.mcu[start:start+size], "little")
        cpu.mem_unmap(BASE+0x5000, 4096)
        cpu.mmio_map(BASE+0x5000, 4096, read_dsp, 0x5000, self.write, 0x5000)
        from unicorn import UC_PROT_EXEC, UC_PROT_READ
        for start, length in ((0, 0x5000), (0x6000, split-0x6000)):
            cpu.mem_protect(BASE+start, length, UC_PROT_EXEC | UC_PROT_READ)
        cpu.mmio_map(CONTENT, SIZE-split, self.read, split, self.write, split)
        cpu.mmio_map(BASE+ALIAS, SIZE, self.read, 0, self.write, 0)
