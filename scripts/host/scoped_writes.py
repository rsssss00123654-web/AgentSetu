"""Linux Landlock write-scope layer, additional to the native Codex sandbox.

Landlock constrains content writes, truncation, creation, removal and rename.
An enclosing read-only mount namespace additionally protects metadata outside
approved roots. This is not a read/confidentiality sandbox. The trusted CLI
may write dedicated runtime directories; its native sandbox must still
constrain agent commands and network access.
"""
import argparse
import ctypes
import os
from pathlib import Path
import platform
import re
import stat
import subprocess
import sys
import tempfile

# Linux UAPI ABI 3 adds TRUNCATE. Do not run with weaker/unknown support.
CREATE_RULESET, ADD_RULE, RESTRICT_SELF = 444, 445, 446
CREATE_VERSION, PATH_BENEATH = 1, 1
WRITE, REMOVE_DIR, REMOVE_FILE = 1 << 1, 1 << 4, 1 << 5
MAKE_CHAR, MAKE_DIR, MAKE_REG = 1 << 6, 1 << 7, 1 << 8
MAKE_SOCK, MAKE_FIFO, MAKE_BLOCK, MAKE_SYM = (1 << n for n in range(9, 13))
REFER, TRUNCATE = 1 << 13, 1 << 14
HANDLED = WRITE | REMOVE_DIR | REMOVE_FILE | MAKE_CHAR | MAKE_DIR | MAKE_REG | MAKE_SOCK | MAKE_FIFO | MAKE_BLOCK | MAKE_SYM | REFER | TRUNCATE
FILE_RIGHTS = WRITE | TRUNCATE
DIR_RIGHTS = FILE_RIGHTS | REMOVE_DIR | REMOVE_FILE | MAKE_DIR | MAKE_REG | REFER
RUNTIME_RIGHTS = DIR_RIGHTS | MAKE_SOCK | MAKE_FIFO | MAKE_SYM
MAX_ENTRIES = 20_000
RUNTIME_TMP_BYTES = 128 * 1024 * 1024

# Total filesystem capacity, not a sample of inode sizes. The owner supplies
# dedicated volumes; no elevated mount operations are performed by this helper.
PERSISTENT_VOLUME_BYTES = 2 * 1024 * 1024 * 1024
PERSISTENT_RESERVE_BYTES = 32 * 1024 * 1024
MOUNTINFO_MAX_BYTES = 2 * 1024 * 1024


def volume_capacity(path, statvfs=os.statvfs):
    info = statvfs(path)
    capacity = info.f_blocks * info.f_frsize
    check(info.f_frsize > 0 and 0 < capacity <= PERSISTENT_VOLUME_BYTES,
          "persistent filesystem is not bounded")
    check(info.f_bavail * info.f_frsize >= PERSISTENT_RESERVE_BYTES,
          "persistent filesystem reserve unavailable")
    return capacity


def mount_records(raw):
    check(len(raw) <= MOUNTINFO_MAX_BYTES, "mount table too large")
    def decode(value):
        return re.sub(r"\\(040|011|012|134)", lambda m: chr(int(m[1], 8)), value)
    records = []
    for line in raw.decode("utf-8", errors="surrogateescape").splitlines():
        fields = line.split(" ")
        separator = fields.index("-")
        check(separator >= 6 and len(fields) >= separator + 4, "invalid mount table")
        major, minor = map(int, fields[2].split(":"))
        root, mount = map(lambda field: Path(decode(field)), fields[3:5])
        check(root.is_absolute() and mount.is_absolute(), "invalid mount path")
        records.append((mount, root, (major, minor), fields[separator+1]))
    return records


def require_persistent_quota(*paths, records=None, stat_path=os.stat, statvfs=os.statvfs):
    if records is None:
        with open("/proc/self/mountinfo", "rb") as source:
            records = mount_records(source.read(MOUNTINFO_MAX_BYTES + 1))
    for path in paths:
        path = Path(path)
        check(path.resolve(strict=True) == path and path.is_dir(), "invalid persistent directory")
        candidates = [row for row in records if path.is_relative_to(row[0])]
        check(bool(candidates), "persistent mount not identified")
        depth = max(len(row[0].parts) for row in candidates)
        selected = [row for row in candidates if len(row[0].parts) == depth]
        check(len(selected) == 1, "ambiguous persistent mount")
        mount, root, device, fs = selected[0]
        check(mount != Path("/") and root == Path("/") and fs in {"ext4", "xfs", "tmpfs"},
              "dedicated bounded filesystem required")
        actual = stat_path(path).st_dev
        check((os.major(actual), os.minor(actual)) == device and
              stat_path(mount.parent).st_dev != actual, "persistent mount device mismatch")
        check(not any(other != mount and other.is_relative_to(path)
                      for other, _, _, _ in records), "nested persistent mounts prohibited")
        volume_capacity(path, statvfs)


class Ruleset(ctypes.Structure):
    _fields_ = [("handled_access_fs", ctypes.c_uint64)]


class PathRule(ctypes.Structure):
    _pack_ = 1
    _fields_ = [("allowed_access", ctypes.c_uint64), ("parent_fd", ctypes.c_int32)]


def check(ok, message):
    if not ok:
        raise ValueError(message)


def validated_roots(workspace, approved):
    workspace = Path(workspace)
    check(workspace.is_absolute() and workspace.resolve(strict=True) == workspace and workspace.is_dir(), "invalid scoped workspace")
    check(1 <= len(approved) <= 12, "invalid write roots")
    result = []
    entries = 0
    for relative in approved:
        parts = relative.split("/")
        check(all(part and part not in (".", "..", ".git", ".github") for part in parts), "invalid write root")
        path = workspace / relative
        check(path.resolve(strict=True) == path and path != workspace and path.is_relative_to(workspace),
              "write roots must be existing ordinary files or directories")
        mode = path.lstat()
        if stat.S_ISREG(mode.st_mode):
            check(mode.st_nlink == 1, "hard-linked write root refused")
            result.append((path, FILE_RIGHTS))
            continue
        check(stat.S_ISDIR(mode.st_mode), "invalid write root type")
        # A hard link to an outside inode would otherwise let an allowed write
        # mutate outside contents. Symlinks/special files in writable trees
        # are also rejected. Check at each dispatch under the dedicated-clone contract.
        for parent, dirs, names in os.walk(path, followlinks=False, onerror=lambda e: (_ for _ in ()).throw(e)):
            for name in dirs + names:
                entries += 1
                check(entries <= MAX_ENTRIES, "write-root inventory exceeds limit")
                info = (Path(parent) / name).lstat()
                check(stat.S_ISDIR(info.st_mode) or
                      (stat.S_ISREG(info.st_mode) and info.st_nlink == 1), "unsafe entry in write root")
        result.append((path, DIR_RIGHTS))
    return result


def libc():
    check(sys.platform == "linux" and platform.machine() in {"x86_64", "aarch64"}, "unsupported scoped write platform")
    lib = ctypes.CDLL(None, use_errno=True)
    lib.syscall.restype = ctypes.c_long
    return lib


def syscall(lib, number, *args):
    result = lib.syscall(ctypes.c_long(number), *args)
    if result < 0:
        errno = ctypes.get_errno()
        raise OSError(errno, os.strerror(errno))
    return result


def abi():
    return syscall(libc(), CREATE_RULESET, ctypes.c_void_p(), ctypes.c_size_t(0), ctypes.c_uint(CREATE_VERSION))


def apply_scope(rules):
    lib = libc()
    check(abi() >= 3, "scoped write enforcement requires Landlock ABI 3 or newer")
    attr = Ruleset(HANDLED)
    fd = syscall(lib, CREATE_RULESET, ctypes.byref(attr), ctypes.c_size_t(ctypes.sizeof(attr)), ctypes.c_uint(0))
    try:
        for path, rights in rules:
            parent = os.open(path, os.O_PATH | os.O_NOFOLLOW | os.O_CLOEXEC)
            try:
                rule = PathRule(rights, parent)
                syscall(lib, ADD_RULE, ctypes.c_int(fd), ctypes.c_int(PATH_BENEATH), ctypes.byref(rule), ctypes.c_uint(0))
            finally:
                os.close(parent)
        # Mandatory no-new-privileges before restricting this process and descendants.
        if lib.prctl(38, 1, 0, 0, 0) != 0:
            errno = ctypes.get_errno()
            raise OSError(errno, os.strerror(errno))
        syscall(lib, RESTRICT_SELF, ctypes.c_int(fd), ctypes.c_uint(0))
    finally:
        os.close(fd)


def wrapped_command(workspace, approved, runtime, command, bwrap="/usr/bin/bwrap", bounded_runtime=None, persistent_runtime=None, read_only=False):
    helper = Path(__file__).resolve()
    check(not helper.is_relative_to(workspace), "trusted host helper must be installed outside the workspace")
    args = [sys.executable, "-I", str(helper), "--workspace", str(workspace)]
    if read_only:
        check(not approved, "read-only workspace cannot allow writes")
        args += ["--read-only"]
    for path in approved:
        args += ["--allow", path]
    for path in runtime:
        args += ["--runtime", str(path)]
    if bounded_runtime is not None:
        args += ["--bounded-runtime", str(bounded_runtime)]
    if persistent_runtime is not None:
        args += ["--persistent-runtime", str(persistent_runtime)]
    return args + ["--bwrap", str(bwrap), "--", *command]


def metadata_mount_command(bwrap, workspace, rules, command, bounded_runtime=None):
    """Outer mount confinement; keep network for the trusted API client only."""
    executable = Path(bwrap).resolve(strict=True)
    check(Path(bwrap).is_absolute() and executable.is_file() and os.access(executable, os.X_OK)
          and not executable.is_relative_to(workspace), "trusted bubblewrap required")
    args = [str(executable), "--unshare-user", "--unshare-pid", "--unshare-ipc",
            "--cap-drop", "ALL", "--die-with-parent", "--new-session",
            "--ro-bind", "/", "/", "--proc", "/proc", "--dev", "/dev"]
    for path, _ in rules:
        if path == bounded_runtime:
            args += ["--size", str(RUNTIME_TMP_BYTES), "--tmpfs", str(path)]
        else:
            args += ["--bind", str(path), str(path)]
    return args + ["--chdir", str(workspace), "--", *command]


def preflight(parent, bwrap="/usr/bin/bwrap", fixture_diagnostics=False):
    """Exercise real kernel effects in a disposable process; never fall back."""
    probe = """
from pathlib import Path
from os import rename, truncate, chmod, setxattr, utime
status = dict(line.split(':', 1) for line in Path('/proc/self/status').read_text().splitlines() if ':' in line)
assert int(status['CapEff'].strip(), 16) == 0
assert int(status['NoNewPrivs'].strip()) == 1
def denied(change):
    try: change()
    except OSError: return
    raise SystemExit(2)
Path('allowed.txt').write_text('ok')
Path('allowed-dir/new').write_text('ok')
import os, sys
scratch = Path(sys.argv[1])
space = os.statvfs(scratch)
assert space.f_blocks * space.f_frsize <= 128 * 1024 * 1024
sys.path.insert(0, sys.argv[2])
from scoped_writes import require_persistent_quota
require_persistent_quota(scratch)
(scratch / 'inside-only').write_text('fixture')
denied(lambda: Path('sibling.txt').write_text('bad'))
denied(lambda: Path('new-sibling').write_text('bad'))
denied(lambda: truncate('sibling.txt', 0))
denied(lambda: rename('allowed-dir/new', 'out'))
denied(lambda: Path('sibling.txt').unlink())
denied(lambda: Path('../outside.txt').write_text('bad'))
denied(lambda: chmod('sibling.txt', 0o777))
denied(lambda: chmod('../outside.txt', 0o777))
denied(lambda: utime('sibling.txt', (1, 1)))
denied(lambda: setxattr('sibling.txt', 'user.agentsetu', b'bad'))
print('SCOPED_WRITES_READY')
"""
    with tempfile.TemporaryDirectory(prefix="scope-preflight-", dir=parent) as raw:
        root = Path(raw)
        work = root / "workspace"
        work.mkdir()
        (work / "allowed.txt").write_text("before")
        (work / "sibling.txt").write_text("before")
        (work / "allowed-dir").mkdir()
        (root / "outside.txt").write_text("before")
        scratch = root / "scratch"
        scratch.mkdir()
        command = wrapped_command(work, ["allowed.txt", "allowed-dir"], [scratch],
                                  [sys.executable, "-I", "-c", probe, str(scratch), str(Path(__file__).resolve().parent)], bwrap=bwrap,
                                  bounded_runtime=scratch)
        result = subprocess.run(command, cwd=work, env={"PATH": os.defpath}, capture_output=True, timeout=20)
        if fixture_diagnostics and (result.returncode != 0 or result.stdout != b"SCOPED_WRITES_READY\n"):
            # Disposable fixed-content fixture only. Never log production child output.
            raise ValueError(f"native scoped write fixture failed (exit {result.returncode}): {result.stderr[:2048].decode(errors='replace')}")
        check(result.returncode == 0 and result.stdout == b"SCOPED_WRITES_READY\n", "native scoped write preflight failed")
        check(stat.S_IMODE((work / "sibling.txt").stat().st_mode) != 0o777 and
              stat.S_IMODE((root / "outside.txt").stat().st_mode) != 0o777, "native metadata scope mismatch")
        check(not (scratch / "inside-only").exists(), "bounded scratch escaped mount")
        check((work / "allowed.txt").read_text() == "ok" and (work / "allowed-dir/new").read_text() == "ok"
              and (work / "sibling.txt").read_text() == "before" and (root / "outside.txt").read_text() == "before"
              and not (work / "new-sibling").exists() and not (work / "out").exists(), "native write scope effects mismatch")


def main():
    if len(sys.argv) >= 3 and sys.argv[1] == "--check-quota":
        try:
            require_persistent_quota(*(Path(p).resolve(strict=True) for p in sys.argv[2:]))
        except (ValueError, OSError):
            sys.exit("AgentSetu dedicated persistent storage quota unavailable.")
        print("AgentSetu persistent storage quota verified.")
        return
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--workspace", required=True, type=Path)
    parser.add_argument("--allow", action="append", default=[])
    parser.add_argument("--read-only", action="store_true")
    parser.add_argument("--runtime", action="append", default=[], type=Path)
    parser.add_argument("--bwrap", default="/usr/bin/bwrap")
    parser.add_argument("--bounded-runtime", type=Path)
    parser.add_argument("--persistent-runtime", type=Path)
    parser.add_argument("--landlock-inner", action="store_true", help=argparse.SUPPRESS)
    parser.add_argument("command", nargs=argparse.REMAINDER)
    args = parser.parse_args()
    try:
        if args.read_only:
            check(not args.allow and args.workspace.resolve(strict=True) == args.workspace and args.workspace.is_dir(),
                  "invalid read-only workspace")
            rules = []
        else:
            rules = validated_roots(args.workspace, args.allow)
        check(len(args.runtime) <= 2, "too many runtime directories")
        for path in args.runtime:
            check(path.resolve(strict=True) == path and path.is_dir() and
                  not path.is_relative_to(args.workspace) and not args.workspace.is_relative_to(path),
                  "runtime must be separate from the workspace")
            rules.append((path, RUNTIME_RIGHTS))
        if args.bounded_runtime is not None:
            check(args.bounded_runtime in args.runtime and args.runtime.count(args.bounded_runtime) == 1,
                  "bounded runtime must be a dedicated runtime directory")
        check(len(args.command) > 1 and args.command[0] == "--" and Path(args.command[1]).is_absolute(), "trusted absolute executable required")
        if args.persistent_runtime is not None:
            check(args.persistent_runtime in args.runtime and args.persistent_runtime != args.bounded_runtime,
                  "invalid persistent runtime")
            if args.landlock_inner:
                # Approved bind mounts change the namespace topology; the same
                # filesystem capacity must still hold in the execution namespace.
                for path in [args.workspace, args.persistent_runtime]:
                    volume_capacity(path)
            else:
                require_persistent_quota(args.workspace, args.persistent_runtime)
        if not args.landlock_inner:
            inner = [sys.executable, "-I", str(Path(__file__).resolve()), "--landlock-inner", *sys.argv[1:]]
            if args.bounded_runtime is not None:
                check(not any(args.bounded_runtime.iterdir()), "bounded runtime must be empty")
            mounted = metadata_mount_command(args.bwrap, args.workspace, rules, inner, args.bounded_runtime)
            os.execv(mounted[0], mounted)
        if args.bounded_runtime is not None:
            space = os.statvfs(args.bounded_runtime)
            check(0 < space.f_blocks * space.f_frsize <= RUNTIME_TMP_BYTES, "bounded runtime mount not enforced")
        apply_scope(rules)
        os.execv(args.command[1], args.command[1:])
    except (ValueError, OSError):
        # No paths, environment, prompts or credentials in the diagnostic.
        parser.exit(126, "AgentSetu scoped write enforcement unavailable; no CLI dispatched.\n")


if __name__ == "__main__":
    main()
