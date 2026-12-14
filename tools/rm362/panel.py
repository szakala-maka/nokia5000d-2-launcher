"""Track DCS windows, including short transfers and offsets from the MCU."""
import struct


class Panel:
    def __init__(self):
        self.pixels = bytearray(240 * 320 * 3)
        self.command = None
        self.buf = bytearray()
        self.cols, self.rows = (0, 239), (0, 319)
        self.origin = (0, 0)
        self.on = False
        self.transfers = self.data_bytes = 0

    def write(self, cpu, access, addr, size, value, _):
        if size != 1:
            raise RuntimeError("Unexpected LCD bus width")
        if addr == 0x03400020:
            self.data_bytes += 1
            if len(self.buf) < 240 * 320 * 3:
                self.buf.append(value)
        elif addr == 0x03400000:
            # Command sequences have a leading 00 byte.
            self.commit()
            self.command = value
            if value in (0x28, 0x29):
                self.on = value == 0x29

    def commit(self):
        if self.command in (0x2a, 0x2b) and len(self.buf) == 4:
            bounds = struct.unpack(">HH", self.buf)
            if self.command == 0x2a:
                self.cols = bounds
            else:
                self.rows = bounds
        elif self.command == 0x2c and self.buf:
            left, right = self.cols
            top, bottom = self.rows
            width, height = right-left+1, bottom-top+1
            if (width, height) == (240, 320):
                self.origin = (left, top)
            if width > 0 and height > 0:
                x = left - self.origin[0]
                for row in range(min(height, (len(self.buf)//3 + width-1)//width)):
                    y = row + top - self.origin[1]
                    begin = max(0, -x)
                    end = min(width, 240-x, len(self.buf)//3 - row*width)
                    if 0 <= y < 320 and begin < end:
                        src = (row*width + begin)*3
                        dst = (y*240 + x + begin)*3
                        length = (end-begin)*3
                        self.pixels[dst:dst+length] = self.buf[src:src+length]
                self.transfers += 1
        self.buf.clear()
