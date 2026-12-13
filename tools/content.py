"""Static extraction and comparison of the supplied RM-362 05.45 content images."""
from collections import Counter
import hashlib
from io import BytesIO
import json
from pathlib import Path, PureWindowsPath
import re
import struct
from xml.etree import ElementTree as ET
from zipfile import ZipFile

from PIL import Image


ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "RM-362 v.05.45 5000"
OUTPUT = ROOT / "build" / "content"
MENU = "predefhiddenfolder/predefmenus/menusettings.xml"
DEFAULTS = "predefhiddenfolder/predefisasettings/variantdefaults/variant_defaults.wbxml"


def check(ok, detail):
    if not ok:
        raise ValueError(detail)


def digest(data):
    return hashlib.sha256(data).hexdigest()


def filename(name):
    """Only one literal filename component from a directory or a flat NTH."""
    check(name and not re.search(r'[<>:"/\\|?*\x00-\x1f]', name)
          and not name.endswith((" ", ".")) and not PureWindowsPath(name).is_reserved(),
          f"Invalid filename {name!r}")
    return name


def save(path, data):
    check(path.resolve().is_relative_to(OUTPUT.resolve()), f"Outside output tree: {path}")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)
    check(path.read_bytes() == data, f"Readback failed for {path}")


def report(path, obj):
    save(path, (json.dumps(obj, indent=2, ensure_ascii=False) + "\n").encode())


def unpack_image(image, stats):
    """Strip DCT4 records and read consecutive written sectors in erase blocks."""
    check(image[0] == 0xA2 and image[11:16] == b"DCT4\0", "Not a DCT4 content image")
    offset = 5 + int.from_bytes(image[1:5], "big")
    raw = bytearray()
    while offset < len(image):
        header = image[offset:offset+10]
        check(len(header) == 10 and header[0] == 0x14 and sum(header[1:]) % 256 == 255,
              f"Bad record header at {offset:#x}")
        address = int.from_bytes(header[1:5], "big")
        size = int.from_bytes(header[6:9], "big")
        check(address == 0x2180000 + len(raw) and size == 0x4000, f"Bad block at {address:#x}")
        payload = image[offset+10:offset+10+size]
        check(len(payload) == size and (sum(payload) + header[5]) % 256 == 0,
              f"Bad payload at {address:#x}")
        raw.extend(payload)
        offset += 10 + size

    check(len(raw) and len(raw) % 0x20000 == 0, "Incomplete erase block")
    volume = bytearray()
    for start in range(0, len(raw), 0x20000):
        block = raw[start:start+0x20000]
        last = start + len(block) == len(raw)
        flag = b"\xc0" if last else b"\0"
        check(block[:8] == b"\xf0\xf0\0\1\xff" + flag + b"\0\0"
              and block[-24:] == b"\xff"*22 + b"\xf0\xf0", f"Block framing at {start:#x}")
        for pos in range(8, len(block)-24, 520):
            tag = block[pos:pos+8]
            if last and tag == b"\xff"*8:
                check(block[pos:-24] == b"\xff"*(len(block)-24-pos), "Nonempty erased sector")
                break
            expected = len(volume) // 512
            check(tag == struct.pack(">II", 0xFFF0FFFF, expected), f"Sector {expected} missing")
            volume.extend(block[pos+8:pos+520])
    stats.update(records=len(raw)//0x4000, blocks=len(raw)//0x20000,
                 written_sectors=len(volume)//512, written_sha256=digest(volume))
    return bytes(volume)


def long_name(parts, short):
    if not parts:
        base, ext = (s.decode("cp437").rstrip() for s in (short[:8], short[8:]))
        return base + ("." + ext if ext else "")
    checksum = 0
    for byte in short:
        checksum = (((checksum >> 1) | (checksum << 7)) + byte) & 255
    chunks = []
    for i, part in enumerate(reversed(parts), 1):
        order = i | (0x40 if i == len(parts) else 0)
        check(part[0] == order and part[13] == checksum, f"Bad long name for {short!r}")
        chunks.append(part[1:11] + part[14:26] + part[28:32])
    return b"".join(chunks).decode("utf-16le").split("\0")[0]


def fat16(volume, stats):
    bps, spc, reserved, copies, root_entries, total, media, fat_size = struct.unpack_from(
        "<HBHBHHBH", volume, 11)
    check(volume[510:512] == b"\x55\xaa" and volume[54:62] == b"FAT16   "
          and (bps, spc, copies) == (512, 1, 2), "Unexpected FAT layout")
    a, b, c = [(reserved + i * fat_size) * bps for i in range(3)]
    check(volume[a:b] == volume[b:c], "FAT copies differ")
    fat = struct.unpack(f"<{(b-a)//2}H", volume[a:b])
    data_start = c + root_entries * 32
    check(fat[0] == 0xff00 | media and data_start <= len(volume) <= total*bps,
          "Invalid FAT geometry")
    used = set()
    files, folders = {}, []

    def chain(cluster, name):
        data = bytearray()
        while True:
            pos = data_start + (cluster-2)*bps
            check(2 <= cluster < len(fat) and pos+bps <= len(volume) and cluster not in used,
                  f"Invalid, shared or cyclic cluster {cluster} for {name}")
            used.add(cluster)
            data.extend(volume[pos:pos+bps])
            cluster = fat[cluster]
            if cluster >= 0xfff8:
                return bytes(data)

    def visit(directory, prefix=""):
        parts, names = [], set()
        for pos in range(0, len(directory), 32):
            row = directory[pos:pos+32]
            if not row[0]:
                break
            if row[0] == 0xe5:
                parts.clear()
                continue
            if row[11] == 0x0f:
                parts.append(row)
                continue
            name = long_name(parts, row[:11])
            parts.clear()
            if row[11] & 8 or name in (".", ".."):
                continue
            path = prefix + filename(name)
            check(name.casefold() not in names, f"Duplicate file {path}")
            names.add(name.casefold())
            cluster, size = struct.unpack_from("<HI", row, 26)
            if row[11] & 16:
                folders.append(path)
                visit(chain(cluster, path), path + "/")
            else:
                data = chain(cluster, path) if cluster else b""
                check(len(data) == ((size+bps-1)//bps)*bps, f"Chain length for {path}")
                files[path] = data[:size]
        check(not parts, f"Dangling long name in {prefix}")

    visit(volume[c:data_start])
    check(used == {i for i in range(2, len(fat)) if fat[i]}, "Unreferenced FAT allocation")
    stats.update(declared_sectors=total, allocated_clusters=len(used), directories=len(folders),
                 files=len(files), file_bytes=sum(map(len, files.values())))
    return folders, files


def default_theme(data):
    """Decode the two theme values in this WBXML dialect, including STR_T(0)."""
    check(data[:6] == bytes.fromhex("01 81 80 80 12 6a") and data[6] < 128, "WBXML header")
    table = data[7:7+data[6]]
    check(table.endswith(b".nth\0") and table.count(b"\0") == 1, "WBXML string table")
    if table.startswith(b"C:\\predefgallery\\predefthemes\\"):
        fields = re.findall(rb"\xa4\x12\x03([01])\x00\x11\x17\x83\x00\x01", data[7+len(table):])
        check(fields == [b"0", b"1"], "03.50 WBXML theme fields")
        return table[3:-1].decode().replace("\\", "/")
    values = re.findall(rb"\xa4\x12\x03([01])\x00\x11\x17\x03([^\0]*)\x00\x83\x00\x01",
                        data[7+len(table):])
    check([key for key, _ in values] == [b"0", b"1"], "WBXML theme fields")
    path, name = [(prefix + table[:-1]).decode() for _, prefix in values]
    check(path == "C:\\predefgallery\\predefthemes\\" + name, "Inconsistent default theme")
    return path[3:].replace("\\", "/")


def theme(data, folder):
    with ZipFile(BytesIO(data)) as archive:
        members = {}
        for info in archive.infolist():
            name = filename(info.filename)
            check(name.casefold() not in {n.casefold() for n in members}, f"Duplicate {name}")
            content = archive.read(info)  # checks the member CRC
            save(folder / name, content)
            meta = {"bytes": len(content), "sha256": digest(content)}
            if content.startswith(b"NFIM0001"):
                width, height = struct.unpack_from(">II", content, 8)
                meta.update(format="NFIM0001", width=width, height=height)
            members[name] = meta
        descriptor, = [name for name in members if name.endswith(".xml")]
        root = ET.fromstring(archive.read(descriptor))

    for node in root.iter():
        for value in node.attrib.values():
            if value.lower().endswith((".jpg", ".gif", ".png")):
                check(value in members, f"Missing {value} in {folder.name}")
    result = dict(descriptor=descriptor, title=root.attrib["name"], version=root.attrib["version"])
    if descriptor == "theme_descriptor.xml":
        result.update(wallpaper=root.find("wallpaper").attrib["main_display_graphics"],
                      grid_background=root.find("background").attrib["grid_menu_bg"],
                      grid_selection=root.find("highlight").attrib["grid"],
                      colors=root.find("colors").attrib)
        if (saver := root.find("screensaver")) is not None:
            result["screensaver"] = saver.attrib["main_display_graphics"]
    else:
        grid = root.find(".//grid-menu")
        result.update(xml_version=root.find("descriptor").attrib["xml-version"],
                      wallpaper=root.find(".//idle/wallpaper/image").attrib["source"],
                      grid_background=grid.find("background").attrib["source"],
                      grid_selection=grid.find("selected/background").attrib["source"],
                      idle_font=root.find(".//idle/font").attrib,
                      grid_font=grid.find("unselected/font").attrib,
                      selected_font=grid.find("selected/font").attrib)
        if (saver := root.find(".//idle/screensaver/image")) is not None:
            result["screensaver"] = saver.attrib["source"]
    result["members"] = members
    return result


def fields(data):
    lines = re.sub(rb"\r?\n ", b"", data).splitlines()
    return {key.decode(): value.strip().decode() for line in lines if line.startswith(b"MIDlet-")
            for key, _, value in [line.partition(b":")]}


def jar(path, files, folder):
    data = files[path]
    jad = fields(files[path[:-4] + ".jad"])
    # EJ Download! retains the short name in the JAD after regional packaging.
    expected = "down.jar" if Path(path).name == "down_EIEJEKEQ.jar" else Path(path).name
    check(jad["MIDlet-Jar-URL"] == expected and int(jad["MIDlet-Jar-Size"]) == len(data),
          f"Invalid JAD reference for {path}")
    with ZipFile(BytesIO(data)) as archive:
        check(archive.testzip() is None, f"JAR CRC error: {path}")
        manifest = fields(archive.read("META-INF/MANIFEST.MF"))
        for key in ("MIDlet-Name", "MIDlet-Vendor", "MIDlet-Version", "MIDlet-1"):
            check(jad[key] == manifest[key], f"{path} differs from JAD in {key}")
        _, icon, entry = (s.strip() for s in manifest["MIDlet-1"].split(","))
        check(entry.replace(".", "/") + ".class" in archive.namelist(), f"Missing class in {path}")
        icon = icon.lstrip("/")
        png = archive.read(icon)
        with Image.open(BytesIO(png)) as image:
            image.verify()
        icon_file = filename(manifest["MIDlet-Name"] + ".png")
        save(folder / icon_file, png)
        return dict(path=path, name=manifest["MIDlet-Name"], vendor=manifest["MIDlet-Vendor"],
                    version=manifest["MIDlet-Version"], entry=entry, icon=icon,
                    icon_file="icons/" + icon_file, members=len(archive.infolist()),
                    bytes=len(data), sha256=digest(data))


def extract(source):
    variant = source.name.split(".image_")[1]
    out = OUTPUT / variant
    image = source.read_bytes()
    stats = dict(source=source.name, sha256=digest(image))
    folders, files = fat16(unpack_image(image, stats), stats)
    default = default_theme(files[DEFAULTS])
    menu = ET.fromstring(files[MENU])
    stats.update(default_theme=default, mainmenuview=menu.find("mainmenuview").attrib["value"],
                 goto=[n.attrib["name"] for n in menu.findall("gotomenu/menuitem")])
    for name in folders:
        dest = out / "fs" / name
        check(dest.resolve().is_relative_to(OUTPUT.resolve()), f"Invalid folder {name}")
        dest.mkdir(parents=True, exist_ok=True)
    index, themes, apps = {}, {}, []
    for path, data in files.items():
        save(out / "fs" / path, data)
        meta = dict(bytes=len(data), sha256=digest(data))
        if path.endswith((".jpg", ".gif")):
            with Image.open(BytesIO(data)) as image:
                meta.update(format=image.format, width=image.width, height=image.height)
                image.verify()
        elif path.endswith(".nth"):
            themes[path] = theme(data, out / "themes" / Path(path).stem)
        elif path.endswith(".jar"):
            apps.append(jar(path, files, out / "icons"))
        index[path] = meta
    check(default in themes, f"Default theme not present in {variant}")
    stats.update(themes=len(themes), theme_members=sum(len(t["members"]) for t in themes.values()),
                 jars=len(apps), extensions=dict(Counter(Path(k).suffix for k in files)))
    report(out / "files.json", index)
    report(out / "themes.json", themes)
    report(out / "jars.json", apps)
    print(f"{variant}: {len(index)} files, {len(themes)} themes, {len(apps)} JARs, {default}")
    return stats, {k: v["sha256"] for k, v in index.items()}


def main():
    variants, hashes = {}, {}
    sources = sorted(SOURCE.glob("rm362__05.45.image_el_*"))
    check([f.name.split("_")[-1] for f in sources] == ["black", "blu", "gre", "pur"],
          f"Expected four supplied images under {SOURCE}")
    for source in sources:
        name = source.name.split(".image_")[1]
        variants[name], hashes[name] = extract(source)
    paths = sorted(set().union(*hashes.values()))
    differences = {}
    for path in paths:
        values = {key: files.get(path) for key, files in hashes.items()}
        if len(set(values.values())) > 1:
            differences[path] = values
    shared = len(paths) - len(differences)
    report(OUTPUT / "summary.json", dict(variants=variants, identical_paths=shared,
                                         differing_paths=differences))
    print(f"{shared} identical paths across all images, {len(differences)} differing paths")


if __name__ == "__main__":
    main()
