#!/usr/bin/env python3
"""Copy a mod jar, replacing some entries and adding new ones; everything else is copied byte for byte.

usage: patch_jar.py <in.jar> <out.jar> <entry=file> [<entry=file> ...]
An entry already in the jar is replaced in place; an entry that is not is appended (its folders are added too).
"""
import sys
import zipfile


def main():
    src, dst, *pairs = sys.argv[1:]
    repl = dict(p.split('=', 1) for p in pairs)
    done = set()
    with zipfile.ZipFile(src) as zi, zipfile.ZipFile(dst, 'w', zipfile.ZIP_DEFLATED) as zo:
        names = {i.filename for i in zi.infolist()}
        for info in zi.infolist():
            if info.filename in repl:
                data = open(repl[info.filename], 'rb').read()
                done.add(info.filename)
            else:
                data = zi.read(info.filename)
            zo.writestr(info, data, compress_type=zipfile.ZIP_DEFLATED if not info.is_dir() else zipfile.ZIP_STORED)
        added = []
        for entry in sorted(set(repl) - done):
            parts = entry.split('/')[:-1]
            for k in range(1, len(parts) + 1):
                d = '/'.join(parts[:k]) + '/'
                if d not in names:
                    zo.writestr(zipfile.ZipInfo(d), b'')
                    names.add(d)
            zo.writestr(entry, open(repl[entry], 'rb').read())
            names.add(entry)
            added.append(entry)
    print(f'{dst}: replaced {len(done)} entries, added {len(added)}: {added}')


if __name__ == '__main__':
    main()
