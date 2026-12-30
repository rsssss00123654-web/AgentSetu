"""Attribute selected dependency classes to R8 evidence, without claiming unobserved classes are unreachable."""
import argparse
import csv
import hashlib
import io
import json
from pathlib import Path
import re
import zipfile
from artifact_checksum_gate import read_manifest

MAX_ARCHIVE_ENTRIES = 100_000
MAX_CLASSES = 300_000
MAX_NESTED = 64 * 1024 * 1024
# Release R8 mapping files may be much larger than the compressed APK.
# Bound bytes, line size and class count independently; never load the full report.
MAX_R8_REPORT = 512 * 1024 * 1024
MAX_R8_LINE = 1024 * 1024


def classes_in_jar(archive):
    entries = archive.infolist()
    if len(entries) > MAX_ARCHIVE_ENTRIES or len({e.filename for e in entries}) != len(entries):
        raise ValueError("Archive entry limit or duplicate entry")
    return {e.filename[:-6].replace("/", ".") for e in entries
            if not e.is_dir() and e.filename.endswith(".class") and not e.filename.startswith("META-INF/")}


def class_index(path):
    if path.suffix not in {".jar",".aar"}:
        return set()
    with zipfile.ZipFile(path) as archive:
        if path.suffix == ".jar":
            return classes_in_jar(archive)
        entries = archive.infolist()
        if len(entries) > MAX_ARCHIVE_ENTRIES or len({e.filename for e in entries}) != len(entries):
            raise ValueError("AAR entry limit or duplicate entry")
        nested = [e for e in entries if e.filename == "classes.jar" or re.fullmatch(r"libs/[^/]+\.jar",e.filename)]
        if len(nested) > 32 or sum(e.file_size for e in nested) > MAX_NESTED:
            raise ValueError("Nested library bound exceeded")
        result=set()
        for e in nested:
            with zipfile.ZipFile(io.BytesIO(archive.read(e))) as jar:
                result.update(classes_in_jar(jar))
        return result


def read_paths(paths, checksums):
    expected={k:v for k,v in read_manifest(checksums).items() if k[0]=="releaseRuntimeClasspath"}
    if paths.is_symlink() or not paths.is_file() or paths.stat().st_size>4*1024*1024:
        raise ValueError("Invalid selected paths inventory")
    actual={}
    with paths.open(newline="", encoding="utf-8") as stream:
        reader=csv.reader(stream,delimiter="\t",quoting=csv.QUOTE_NONE)
        if next(reader,None)!=["configuration","group","module","version","file","path"]:
            raise ValueError("Invalid paths inventory header")
        for row in reader:
            ident=tuple(row[:5])
            if len(row)!=6 or ident not in expected or ident in actual:
                raise ValueError("Mismatch in selected paths inventory")
            path=Path(row[5])
            size,digest=expected[ident]
            if path.is_symlink() or not path.is_file() or path.name!=ident[-1] or path.stat().st_size!=size:
                raise ValueError("Selected binary identity changed")
            with path.open("rb") as f:
                if hashlib.file_digest(f,"sha256").hexdigest()!=digest:
                    raise ValueError("Selected binary checksum changed")
            actual[ident]=(path,size)
    if actual.keys()!=expected.keys():
        raise ValueError("Missing selected runtime artifacts")
    return actual


def r8_classes(path, usage=False):
    if path is None:
        return None
    if path.is_symlink():
        raise ValueError("R8 report must not be a symlink")
    if not path.exists():
        return None
    if not path.is_file():
        raise ValueError("R8 report must be an ordinary file")
    size = path.stat().st_size
    if size > MAX_R8_REPORT:
        raise ValueError(f"R8 report exceeds byte ceiling ({size} > {MAX_R8_REPORT})")
    names=set()
    read = 0
    with path.open("rb") as f:
        while raw := f.readline(MAX_R8_LINE + 1):
            read += len(raw)
            if len(raw)>MAX_R8_LINE or read>MAX_R8_REPORT:
                raise ValueError("R8 report exceeds line or byte ceiling")
            line = raw.decode("utf-8").rstrip("\r\n")
            # Usage's indented member lines and class headers ending ':' are
            # not evidence that the entire class disappeared.
            if usage:
                if re.fullmatch(r"[A-Za-z0-9_.$]+",line):
                    names.add(line)
            else:
                match=re.fullmatch(r"([^\s]+) -> [^\s]+:",line)
                if match: names.add(match[1])
            if len(names)>MAX_CLASSES: raise ValueError("R8 class limit exceeded")
    if read != size:
        raise ValueError("R8 report changed while reading")
    return names


def report(paths, checksums, mapping, usage, source, apk_sha):
    if not re.fullmatch(r"[a-f0-9]{40}",source) or not re.fullmatch(r"[a-f0-9]{64}",apk_sha):
        raise ValueError("Expected exact candidate identity")
    bins=read_paths(paths,checksums)
    mapped=r8_classes(mapping)
    removed=r8_classes(usage,usage=True)
    owners={}; artifacts={}; total=0
    for ident,(path,size) in bins.items():
        classes=class_index(path); total+=len(classes)
        if total>MAX_CLASSES: raise ValueError("Selected class inventory limit exceeded")
        artifacts[ident]=(classes,size)
        for name in classes: owners[name]=owners.get(name,0)+1
    rows=[]
    for ident,(classes,size) in sorted(artifacts.items()):
        unique={name for name in classes if owners[name]==1}
        mapped_only=unique & (mapped or set())
        removed_only=unique & (removed or set())
        conflict=mapped_only & removed_only
        mapped_only-=conflict; removed_only-=conflict
        rows.append({"coordinate":":".join(ident[1:4]),"artifact":ident[4],"artifactBytes":size,
                     "inputClasses":len(classes),"mappingReportedClasses":len(mapped_only),
                     "usageReportedRemovedClasses":len(removed_only),"ambiguousOwners":len(classes-unique),
                     "conflictingEvidence":len(conflict),"unattributedClasses":len(unique-mapped_only-removed_only-conflict)})
    return {"source":source,"apkSha256":apk_sha,"mappingPresent":mapped is not None,"usagePresent":removed is not None,
            "mappingBytes": mapping.stat().st_size if mapped is not None else None,
            "usageBytes": usage.stat().st_size if removed is not None else None,
            "artifacts":rows,"limitation":"Mapping/usage observations are incomplete class attribution, not proof of safe removal. Resources, reflection, JNI, manifests and dynamic behavior require separate review."}


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("paths",type=Path);p.add_argument("checksums",type=Path);p.add_argument("mapping",type=Path)
    p.add_argument("usage",type=Path);p.add_argument("source");p.add_argument("apk_sha")
    args=p.parse_args()
    print(json.dumps(report(args.paths,args.checksums,args.mapping,args.usage,args.source,args.apk_sha),indent=2))
    return 0


if __name__=="__main__":
    raise SystemExit(main())
