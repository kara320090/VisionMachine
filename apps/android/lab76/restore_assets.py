"""Restore the model and JNI assets from the approved school submission APK."""

import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
from zipfile import ZipFile


PROJECT = Path(__file__).resolve().parent


def restore(apk):
    manifest = json.loads((PROJECT / "apk-assets.json").read_text(encoding="utf-8"))
    with apk.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    if digest != manifest["apk_sha256"]:
        raise ValueError("The APK SHA-256 differs from the capstone submission.")

    pending = []
    target = PROJECT / "app/src/main"
    with ZipFile(apk) as archive:
        for name, expected in manifest["assets"].items():
            data = archive.read(name)
            if hashlib.sha256(data).hexdigest() != expected:
                raise ValueError(f"Unexpected SHA-256 for {name}")
            kind, *parts = PurePosixPath(name).parts
            if kind != "assets":
                kind = "jniLibs"
            destination = target.joinpath(kind, *parts)
            if destination.exists() and destination.read_bytes() != data:
                raise ValueError(f"Different file already exists: {destination}")
            pending.append((destination, data))

    for destination, data in pending:
        if not destination.exists():
            destination.parent.mkdir(parents=True, exist_ok=True)
            destination.write_bytes(data)
    return len(pending)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path, help="Path to the school submission APK")
    args = parser.parse_args()
    try:
        count = restore(args.apk)
    except (OSError, ValueError) as exc:
        parser.exit(1, f"{exc}\n")
    print(f"Verified {count} model and JNI assets.")


if __name__ == "__main__":
    main()
