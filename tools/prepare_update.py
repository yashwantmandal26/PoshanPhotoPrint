"""Prepare release assets from the signed compact APK and previous APKs."""
import argparse
import gzip
import hashlib
import json
import shutil
import struct
import subprocess
import tempfile
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
NAME = "PoshanPhotoPrint.apk"


def asset(path):
    data = path.read_bytes()
    return dict(name=path.name, bytes=len(data), sha256=hashlib.sha256(data).hexdigest())


def ranges(path, data):
    with zipfile.ZipFile(path) as z:
        for entry in sorted(z.infolist(), key=lambda i: i.header_offset):
            if entry.compress_size < 64:
                continue
            header = entry.header_offset
            name, extra = struct.unpack_from("<HH", data, header + 26)
            start = header + 30 + name + extra
            end = start + entry.compress_size
            yield entry.filename, start, end


def make_patch(old, new, delta):
    before = old.read_bytes()
    after = new.read_bytes()
    entries = {name: (start, end) for name, start, end in ranges(old, before)}
    with delta.open("wb") as out, gzip.GzipFile(filename="", mode="wb", fileobj=out, mtime=0) as stream:
        stream.write(b"PPP1")
        cursor = 0
        for name, start, end in ranges(new, after):
            if name not in entries:
                continue
            a, b = entries[name]
            if before[a:b] != after[start:end]:
                continue
            if cursor < start:
                stream.write(struct.pack(">ii", -1, start - cursor))
                stream.write(after[cursor:start])
            stream.write(struct.pack(">ii", a, b - a))
            cursor = end
        if cursor < len(after):
            stream.write(struct.pack(">ii", -1, len(after) - cursor))
            stream.write(after[cursor:])


def prepare(old_apks):
    source = ROOT / "app/build/outputs/apk/compact"
    meta = json.loads((source / "output-metadata.json").read_text(encoding="utf8"))
    assert meta["applicationId"] == "com.poshan.photoprint"
    [item] = [i for i in meta["elements"] if not i["filters"]]
    folder = ROOT / "build" / ("release-" + item["versionName"])
    folder.mkdir(parents=True, exist_ok=True)
    apk = folder / NAME
    shutil.copyfile(source / item["outputFile"], apk)
    manifest = dict(code=item["versionCode"], version=item["versionName"], apk=asset(apk), patches={})
    for old in old_apks:
        digest = asset(old)["sha256"]
        if digest == manifest["apk"]["sha256"]:
            continue
        delta = folder / ("from-" + digest[:16] + ".ppp")
        make_patch(old, apk, delta)
        if delta.stat().st_size < apk.stat().st_size:
            manifest["patches"][digest] = asset(delta)
        else:
            delta.unlink()
    (folder / "update.json").write_text(json.dumps(manifest, indent=2), encoding="utf8")
    print(folder)
    print(json.dumps(manifest, indent=2))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("previous", nargs="*", type=Path)
    parser.add_argument("--latest", action="store_true", help="Include the latest GitHub APK as a patch base")
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as tmp:
        if args.latest:
            subprocess.run(["gh", "release", "download", "--pattern", NAME, "--dir", tmp],
                           cwd=ROOT, check=True)
            args.previous.append(Path(tmp) / NAME)
        prepare(args.previous)
