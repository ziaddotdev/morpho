#!/usr/bin/env python3
"""Fail if a shared object in a directory carries a PT_LOAD segment below 16 KB alignment.

New Play uploads require 16 KB page alignment. Linking with -Wl,-z,max-page-size=16384 is not
enough on its own: a segment can still come out aligned to 4 KB, and the resulting binary is
rejected at upload time rather than at build time. This reads the program headers directly, so the
build fails here instead.

Usage: python3 scripts/check-alignment.py <dir> [<dir> ...]
"""
import os
import struct
import sys

PAGE = 16384
PT_LOAD = 1


def load_aligns(path):
    with open(path, "rb") as handle:
        data = handle.read()
    if data[:4] != b"\x7fELF":
        raise ValueError(f"{path}: not an ELF file")
    is64 = data[4] == 2
    if is64:
        phoff = struct.unpack_from("<Q", data, 0x20)[0]
        phentsize = struct.unpack_from("<H", data, 0x36)[0]
        phnum = struct.unpack_from("<H", data, 0x38)[0]
        align_at = 48
        align_fmt = "<Q"
    else:
        phoff = struct.unpack_from("<I", data, 0x1C)[0]
        phentsize = struct.unpack_from("<H", data, 0x2A)[0]
        phnum = struct.unpack_from("<H", data, 0x2C)[0]
        align_at = 28
        align_fmt = "<I"
    aligns = []
    for index in range(phnum):
        offset = phoff + index * phentsize
        if struct.unpack_from("<I", data, offset)[0] != PT_LOAD:
            continue
        aligns.append(struct.unpack_from(align_fmt, data, offset + align_at)[0])
    return aligns


def main(argv):
    bad = []
    checked = 0
    for directory in argv[1:]:
        for name in sorted(os.listdir(directory)):
            path = os.path.join(directory, name)
            if not os.path.isfile(path):
                continue
            try:
                aligns = load_aligns(path)
            except ValueError as error:
                bad.append(str(error))
                continue
            checked += 1
            size_mb = os.path.getsize(path) / 1048576
            print(f"{name:18s} {size_mb:8.2f} MB  PT_LOAD p_align: {aligns}")
            if not aligns:
                bad.append(f"{name}: no PT_LOAD segment")
            for align in aligns:
                if align < PAGE or align % PAGE:
                    bad.append(f"{name}: PT_LOAD p_align {align} is not a multiple of {PAGE}")
    if checked == 0:
        bad.append("no files checked")
    if bad:
        print("16 KB alignment check failed:", file=sys.stderr)
        for line in bad:
            print(f"  {line}", file=sys.stderr)
        return 1
    print(f"16 KB alignment: ok ({checked} files)")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
