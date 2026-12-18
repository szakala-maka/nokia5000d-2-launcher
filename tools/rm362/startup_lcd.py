"""Verify the RM-362 EJ startup LCD and MIDI selection on a silent cold boot."""

from hashlib import sha256
from pathlib import Path

from PIL import Image

from flash import Firmware
from machine import Machine


def main():
    fw = Firmware.load("build/0350/rm362__03.50.mcusw")
    if fw.version != "03.50":
        raise ValueError("Requires RM-362 03.50 EJ blue")
    output = Path("build/startup22")
    output.mkdir(parents=True, exist_ok=True)

    # TONE record 0x58, U002. The length excludes the UTF-16BE name.
    prefix = b"U002" + bytes.fromhex("00000000 23070000 00000653")
    start = fw.ppm.index(prefix + "Wakeup\0".encode("utf-16-be")) + len(prefix) + 14
    score = fw.ppm[start:start + 0x653]
    if sha256(score).hexdigest() != "ead12d740f9fb87e313d759b2a07404cffb80d2a799e9bdf178a57d4154a7f8e":
        raise ValueError("Unexpected Wakeup MIDI")

    machine = Machine(fw)
    machine.run(4200, 180000)
    # Observe the guest MIDI buffer after accepting the no-SIM prompt.
    def buffer():
        return bytes(machine.cpu.mem_read(0x000C0120, len(score)))

    if buffer() == score:
        raise RuntimeError("Wakeup already buffered before accepting")
    machine.press("Return")
    if buffer() != score or not machine.mailbox.requests["E9/00"]:
        raise RuntimeError("Guest did not request the complete Wakeup MIDI")
    print(f"IRQ {machine.irqs}: PPM {start:#x}, {len(score)} bytes match RAM 0xc0120")
    machine.run(2)
    panel = machine.panel
    frame = bytes(panel.pixels)
    print(f"IRQ {machine.irqs}: LCD RGB SHA256 {sha256(frame).hexdigest()}")
    if not panel.on or not machine.mailbox.requests["E9/06"]:
        raise RuntimeError("Startup display or MIDI control missing")
    transfers = panel.transfers
    machine.run(61)
    if panel.transfers != transfers or bytes(panel.pixels) != frame:
        raise RuntimeError("Expected a single static startup frame")
    machine.run(1)
    if machine.reset is not None or not machine.paused or bytes(panel.pixels) == frame:
        raise RuntimeError("Startup did not finish")
    print(f"IRQ {machine.irqs}: startup frame replaced")
    Image.frombytes("RGB", (240, 320), frame).save(output / "startup.png")
    (output / "wakeup.mid").write_bytes(score)


if __name__ == "__main__":
    main()
