"""Prepare release assets from the signed compact APK."""
import hashlib
import json
import shutil
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
NAME = "PoshanPhotoPrint.apk"


def asset(path):
    data = path.read_bytes()
    return dict(name=path.name, bytes=len(data), sha256=hashlib.sha256(data).hexdigest())


def prepare():
    source = ROOT / "app/build/outputs/apk/compact"
    meta = json.loads((source / "output-metadata.json").read_text(encoding="utf8"))
    assert meta["applicationId"] == "com.poshan.photoprint"
    [item] = [i for i in meta["elements"] if not i["filters"]]
    folder = ROOT / "build" / ("release-" + item["versionName"])
    folder.mkdir(parents=True, exist_ok=True)
    apk = folder / NAME
    shutil.copyfile(source / item["outputFile"], apk)
    manifest = dict(code=item["versionCode"], version=item["versionName"], apk=asset(apk))
    (folder / "update.json").write_text(json.dumps(manifest, indent=2), encoding="utf8")
    print(folder)
    print(json.dumps(manifest, indent=2))


if __name__ == "__main__":
    prepare()
