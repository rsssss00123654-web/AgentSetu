#!/usr/bin/env python3
"""Verify and export the exact pinned OpenPhoneUse build subtree without network."""
import argparse
import hashlib
import os
from pathlib import Path
import shutil
import stat

ROOT = Path(__file__).resolve().parents[2]
VENDOR = ROOT / "vendor" / "openphoneuse"
# Git tree assembled solely from the pinned upstream app/, gradle/ and
# root Gradle/license files. Includes all sources, resources and JVM tests.
PINNED_BUILD_TREE = "b35b65ceef4e45d49ee158990a6109dc06945445"


def git_object(kind, body):
    return hashlib.sha1(kind.encode("ascii") + b" " + str(len(body)).encode("ascii") + b"\0" + body).digest()


def tree_digest(directory, *, root=True):
    """Git tree SHA-1, including regular-file content and executable modes."""
    directory = Path(directory)
    if directory.is_symlink() or not directory.is_dir():
        raise ValueError("Expected a regular source directory")
    entries = []
    for child in directory.iterdir():
        name = os.fsencode(child.name)
        mode = child.lstat().st_mode
        if stat.S_ISDIR(mode):
            tag, oid, key = b"40000", tree_digest(child, root=False), name + b"/"
        elif stat.S_ISREG(mode):
            tag = b"100755" if mode & stat.S_IXUSR else b"100644"
            data = child.read_bytes()
            # The pinned .gitattributes declares CRLF for the root Windows wrapper.
            # Git stores LF in its blob; verify those canonical bytes after checkout.
            if root and child.name == "gradlew.bat":
                data = data.replace(b"\r\n", b"\n")
            oid, key = git_object("blob", data), name
        else:
            raise ValueError("Nonregular source entry: " + child.name)
        entries.append((key, tag + b" " + name + b"\0" + oid))
    if not entries:
        raise ValueError("Unexpected empty source directory")
    return git_object("tree", b"".join(entry for _, entry in sorted(entries)))


def verify(directory, expected=PINNED_BUILD_TREE):
    actual = tree_digest(directory).hex()
    if actual != expected:
        raise ValueError("Pinned build tree mismatch; refusing to materialize")
    return actual


def prepare(destination):
    destination = Path(destination).absolute()
    if destination.exists() or destination.is_symlink():
        raise ValueError("Build destination already exists; choose a new directory")
    if destination.resolve().is_relative_to(VENDOR.resolve()):
        raise ValueError("Build destination cannot be inside vendored source")
    verify(VENDOR)
    shutil.copytree(VENDOR, destination)
    verify(destination)
    return destination


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=("prepare", "verify"))
    parser.add_argument("directory", type=Path)
    args = parser.parse_args()
    try:
        if args.command == "prepare":
            target = prepare(args.directory)
            print("Prepared exact pinned build source at", target)
        else:
            print("Verified pinned build tree", verify(args.directory))
    except (ValueError, OSError) as error:
        parser.exit(1, f"Baseline refused: {error}\n")


if __name__ == "__main__":
    main()
