"""Writes the APK again with uncompressed entries on 4-byte boundaries, as Android requires."""
import sys, zipfile
src, dst = zipfile.ZipFile(sys.argv[1]), sys.argv[2]
with zipfile.ZipFile(dst, 'w') as out:
    for i in src.infolist():
        z = zipfile.ZipInfo(i.filename, (2026, 1, 1, 0, 0, 0)); z.compress_type = i.compress_type
        if i.compress_type == 0:
            pad = -(out.fp.tell() + 30 + len(i.filename.encode())) % 4
            z.extra = b'\0' * pad
        out.writestr(z, src.read(i))
