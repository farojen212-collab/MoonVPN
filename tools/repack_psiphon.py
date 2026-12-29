#!/usr/bin/env python3
"""Repackage the official Psiphon Android library (ca.psiphon.aar) so it can coexist
with libv2ray.aar (Xray) inside one APK.

What it does (all renames are the same byte length so constant pools, JNI symbol
names and ELF dynamic strings stay valid):
  * renames the gomobile runtime package `go` -> `pg` in every .class file
  * renames the native library `libgojni.so` -> `libpsipn.so` and the
    System.loadLibrary("gojni") string -> "psipn"
  * rewrites JNI entry points `Java_go_*` -> `Java_pg_*` and class lookups
    `go/Seq`, `go/Universe`, `Lgo/...` -> `pg/...` inside the .so files
  * drops the x86 ABI (not shipped by Moon VPN)

Usage: python -I repack_psiphon.py <ca.psiphon.aar> <out.aar>
"""

import io
import struct
import sys
import zipfile

KEEP_ABIS = ("arm64-v8a", "armeabi-v7a", "x86_64")
SO_PATCHES = (
    (b"Java_go_", b"Java_pg_"),
    (b"Lgo/", b"Lpg/"),
    (b"go/Seq", b"pg/Seq"),
    (b"go/Universe", b"pg/Universe"),
)

PROGUARD = (
    "-keep class pg.** { *; }\n"
    "-keep class psi.** { *; }\n"
    "-keep class ca.psiphon.** { *; }\n"
)


def patch_utf8(value: bytes) -> bytes:
    out = value.replace(b"Lgo/", b"Lpg/")
    if out.startswith(b"go/"):
        out = b"pg/" + out[3:]
    if out == b"gojni":
        out = b"psipn"
    if len(out) != len(value):
        raise ValueError("length changed for %r" % value)
    return out


def patch_class(data: bytes) -> bytes:
    if data[:4] != b"\xca\xfe\xba\xbe":
        raise ValueError("not a class file")
    cp_count = struct.unpack(">H", data[8:10])[0]
    out = bytearray(data[:10])
    i = 10
    n = 1
    while n < cp_count:
        tag = data[i]
        out.append(tag)
        i += 1
        if tag == 1:  # Utf8
            length = struct.unpack(">H", data[i:i + 2])[0]
            raw = data[i + 2:i + 2 + length]
            patched = patch_utf8(raw)
            out += struct.pack(">H", length) + patched
            i += 2 + length
        elif tag in (3, 4, 9, 10, 11, 12, 17, 18):
            out += data[i:i + 4]
            i += 4
        elif tag in (5, 6):
            out += data[i:i + 8]
            i += 8
            n += 1
        elif tag in (7, 8, 16, 19, 20):
            out += data[i:i + 2]
            i += 2
        elif tag == 15:
            out += data[i:i + 3]
            i += 3
        else:
            raise ValueError("unknown constant pool tag %d" % tag)
        n += 1
    out += data[i:]
    return bytes(out)


def patch_so(data: bytes) -> bytes:
    for old, new in SO_PATCHES:
        if len(old) != len(new):
            raise ValueError("bad patch lengths")
        count = data.count(old)
        data = data.replace(old, new)
        print("    %s -> %s : %d" % (old.decode(), new.decode(), count))
    return data


def repack(src_path: str, out_path: str) -> None:
    src = zipfile.ZipFile(src_path)
    out = zipfile.ZipFile(out_path, "w", zipfile.ZIP_DEFLATED, compresslevel=6)

    for info in src.infolist():
        name = info.filename
        if name.endswith("/"):
            continue
        data = src.read(name)

        if name == "classes.jar":
            jar_in = zipfile.ZipFile(io.BytesIO(data))
            buf = io.BytesIO()
            jar_out = zipfile.ZipFile(buf, "w", zipfile.ZIP_DEFLATED)
            patched_classes = 0
            for entry in jar_in.infolist():
                if entry.filename.endswith("/"):
                    continue
                cdata = jar_in.read(entry.filename)
                new_name = ("pg/" + entry.filename[3:]) if entry.filename.startswith("go/") else entry.filename
                if entry.filename.endswith(".class"):
                    cdata = patch_class(cdata)
                    patched_classes += 1
                jar_out.writestr(new_name, cdata)
            jar_out.close()
            out.writestr("classes.jar", buf.getvalue())
            print("  classes.jar: patched %d class files" % patched_classes)
        elif name.startswith("jni/"):
            parts = name.split("/")
            abi = parts[1]
            if abi not in KEEP_ABIS:
                print("  skip", name)
                continue
            if not name.endswith("libgojni.so"):
                out.writestr(name, data)
                continue
            print("  patching", name)
            patched = patch_so(data)
            out.writestr("jni/%s/libpsipn.so" % abi, patched)
        elif name == "proguard.txt":
            out.writestr(name, PROGUARD)
        else:
            out.writestr(name, data)

    out.close()
    print("wrote", out_path)


if __name__ == "__main__":
    if len(sys.argv) != 3:
        print(__doc__)
        sys.exit(2)
    repack(sys.argv[1], sys.argv[2])
