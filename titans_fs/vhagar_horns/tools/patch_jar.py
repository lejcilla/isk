#!/usr/bin/env python3
"""Copy a mod jar, replacing some entries.

usage: patch_jar.py <in.jar> <out.jar> <entry=file> [<entry=file> ...]
"""
import sys
import zipfile


def main():
    src, dst, *pairs = sys.argv[1:]
    repl = dict(p.split('=', 1) for p in pairs)
    done = set()
    with zipfile.ZipFile(src) as zi, zipfile.ZipFile(dst, 'w', zipfile.ZIP_DEFLATED) as zo:
        for info in zi.infolist():
            if info.filename in repl:
                data = open(repl[info.filename], 'rb').read()
                done.add(info.filename)
            else:
                data = zi.read(info.filename)
            zo.writestr(info, data, compress_type=zipfile.ZIP_DEFLATED if not info.is_dir() else zipfile.ZIP_STORED)
    missing = set(repl) - done
    if missing:
        sys.exit(f'not in jar: {sorted(missing)}')
    print(f'{dst}: replaced {len(done)} entries')


if __name__ == '__main__':
    main()
