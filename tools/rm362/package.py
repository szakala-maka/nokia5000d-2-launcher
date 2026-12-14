"""Build a relocatable CPython/Tk Windows kit from a clean x64 Python 3.12 installation."""
from hashlib import sha256
from pathlib import Path
import shutil
import sys
import tarfile
import zipfile

import unicorn

HERE = Path(__file__).resolve().parent
BASE = Path(sys.base_prefix)
SOURCE_HASH = "ea8863f095a0136388694e5a6063afd9bb7650e30243dd6251af59c5ce5601f4"


def package(output, source):
    if sys.platform != "win32" or sys.version_info[:2] != (3,12) or sys.maxsize < 2**32:
        raise RuntimeError("Run under Windows x64 CPython 3.12")
    if unicorn.__version__ != "2.1.4" or sha256(source.read_bytes()).hexdigest() != SOURCE_HASH:
        raise ValueError("Use Unicorn 2.1.4 and its matching source archive")
    output.mkdir(parents=True, exist_ok=False)
    runtime = output / "runtime"
    runtime.mkdir()
    for name in ("pythonw.exe", "python.exe", "python312.dll", "vcruntime140.dll",
                 "vcruntime140_1.dll", "LICENSE.txt"):
        shutil.copyfile(BASE/name, runtime/name)
    for name in ("_bz2.pyd", "_lzma.pyd", "_queue.pyd", "_ctypes.pyd", "_tkinter.pyd",
                 "libffi-8.dll", "tcl86t.dll", "tk86t.dll", "zlib1.dll", "unicodedata.pyd",
                 "select.pyd", "_socket.pyd"):
        shutil.copyfile(BASE/"DLLs"/name, runtime/name)
    for name in ("tcl8", "tcl8.6", "tk8.6"):
        shutil.copytree(BASE/"tcl"/name,runtime/"tcl"/name)
    with zipfile.ZipFile(runtime/"python312.zip","w",zipfile.ZIP_DEFLATED) as lib:
        for directory in ("", "collections", "concurrent", "concurrent/futures", "ctypes",
                          "email", "encodings", "html", "importlib", "importlib/metadata",
                          "importlib/resources", "json", "logging", "re", "tkinter", "urllib",
                          "xml", "xml/parsers", "zipfile", "zipfile/_path"):
            for module in (BASE/"Lib"/directory).glob("*.py"):
                lib.write(module,module.relative_to(BASE/"Lib"))
    # _pth restricts imports to this kit, independent of global Python and the working directory.
    (runtime/"python312._pth").write_text("python312.zip\n.\n../source\n",encoding="ascii")
    uc = Path(unicorn.__file__).parent
    for f in [*uc.rglob("*.py"),uc/"lib"/"unicorn.dll"]:
        target = runtime/f.relative_to(uc.parent)
        target.parent.mkdir(exist_ok=True,parents=True)
        shutil.copyfile(f,target)
    (output/"source").mkdir()
    for file in [*HERE.glob("*.py"), HERE/"DCT4-LICENSE.txt"]:
        shutil.copyfile(file,output/"source"/file.name)
    shutil.copyfile(source, output/"source"/"unicorn-2.1.4.tar.gz")
    with tarfile.open(source) as tar:
        (output/"COPYING.txt").write_bytes(tar.extractfile("unicorn-2.1.4/COPYING").read())
    shutil.copyfile(HERE/"README.md",output/"README.txt")
    (output/"Start RM362.cmd").write_text(
        '@echo off\nstart "" "%~dp0runtime\\pythonw.exe" "%~dp0source\\window.py" %*\n',
        encoding="ascii")
    shutil.make_archive(str(output)+"-x64","zip",output.parent,output.name)


if __name__ == "__main__":
    package(Path(sys.argv[1]),Path(sys.argv[2]))
