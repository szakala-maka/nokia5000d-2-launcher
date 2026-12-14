"""Partial high-level model of the MCU / DSP messaging interface.

RM-362 has two rings of 350 halfwords, measured at 0196C37C (03.50).
No DSP code executes. Basic PhoNet, clock and MIDI control only. Audio is silent.
"""
from collections import Counter

BASE = 0x05000000
SLOTS = 350
STRIDE = SLOTS*2
MCU_HEAD, MCU_TAIL, DSP_HEAD, DSP_TAIL = (BASE+2*STRIDE+i for i in range(0,8,2))
RX, TX = 1 << 10, 1 << 9


class Mailbox:
    def __init__(self, cpu):
        self.cpu = cpu
        self.requests = Counter()
        self.sent = 0

    def _index(self, address):
        n = int.from_bytes(self.cpu.mem_read(address,2), "big")
        if n >= SLOTS:
            raise RuntimeError("Invalid MDI ring cursor")
        return n

    def _advance(self, cursor, pos, count):
        self.cpu.mem_write(cursor, ((pos+count) % SLOTS).to_bytes(2, "big"))

    def _send(self, packet):
        head = self._index(DSP_HEAD)
        words = (len(packet)+1)//2
        if words > (self._index(DSP_TAIL)-head-1) % SLOTS:
            raise RuntimeError("DSP transmit ring full")
        for i in range(words):
            offset = ((head+i) % SLOTS)*2
            self.cpu.mem_write(BASE+STRIDE+offset, packet[i*2:i*2+2].ljust(2,b"\0"))
        self._advance(DSP_HEAD,head,words)
        self.sent += 1

    def service(self, machine):
        if not machine.masks[2] & RX:
            return
        if not self.sent:
            # Model the first announcement as a PhoNet alive response, following
            # the ngfxe UPP model. The real first DSP packet is unconfirmed.
            self._send(bytes.fromhex("12 00 7c da 00 04 00 00 00 01"))
            machine.logs.append("Model - DSP presence sent through MDI")
            machine.pending[2] |= RX
        head, tail = self._index(MCU_HEAD), self._index(MCU_TAIL)
        if head == tail:
            return
        ring = bytes(self.cpu.mem_read(BASE,STRIDE))*2
        while head != tail:
            pos = tail*2
            size = 6 + (int.from_bytes(ring[pos+4:pos+6],"big") & 0x7fff)
            words = (size+1)//2
            if size < 10 or words > (head-tail) % SLOTS:
                raise RuntimeError("Incomplete MDI message")
            msg = ring[pos:pos+size]
            self.requests[f"{msg[3]:02X}/{msg[9]:02X}"] += 1
            if msg[3] == 0xda and msg[9] == 0:
                self._send(bytes([0x12,msg[2],0x7c,0xda,0,4,msg[7],msg[6],msg[8],1]))
                machine.pending[2] |= RX
            elif msg[3] == 0xe9 and msg[9] in (0,4,6,8,0x12):
                # The music server waits for DSP MIDI control replies. The
                # transaction and object IDs come from the request. A zero
                # status is an estimate. No synthesis or streaming is modelled.
                self._send(bytes([0x12,msg[2],0x7c,0xe9,0,8,msg[7],msg[6],msg[8],msg[9]+1,0,0,0,0]))
                machine.pending[2] |= RX
            elif msg[3] == 0xf2 and msg[9] == 3:
                # 65,536 periods of a nominal 32,768 Hz oscillator at 13 MHz.
                payload = b"\0" + (26_000_000).to_bytes(4,"big")
                self._send(bytes([0x12,msg[2],0x7c,0xf2,0,9,msg[7],msg[6],msg[8],4])+payload)
                machine.pending[2] |= RX
            self._advance(MCU_TAIL,tail,words)
            tail = (tail+words) % SLOTS
        machine.pending[2] |= TX
