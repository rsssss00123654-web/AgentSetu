"""Linux isolation for the owner-configured test runner and candidate files."""
import os
from pathlib import Path
import shutil
import stat
import tempfile
import time


MAX_SNAPSHOT_BYTES = 1024 * 1024 * 1024
MAX_SNAPSHOT_FILES = 20_000


def snapshot(source, output, names, check=lambda: None):
    paths = set(names.split(b"\0")) - {b""}
    if len(paths) > MAX_SNAPSHOT_FILES:
        raise ValueError("Test snapshot file limit exceeded")
    remaining = MAX_SNAPSHOT_BYTES
    for name in sorted(paths):
        check()
        path = Path(os.fsdecode(name))
        if path.is_absolute() or not path.parts or any(part in {"..", ".git"} for part in path.parts):
            raise ValueError("Unsafe test snapshot path")
        origin = source / path
        if origin.resolve() != origin:
            raise ValueError("Test snapshot requires ordinary files")
        try:
            mode = origin.lstat().st_mode
        except FileNotFoundError:
            continue  # Deleted tracked file
        if not stat.S_ISREG(mode):
            raise ValueError("Test snapshot requires ordinary files")
        target = output / path
        target.parent.mkdir(parents=True, exist_ok=True)
        with origin.open("rb") as reader, target.open("xb") as writer:
            while chunk := reader.read(1024 * 1024):
                check()
                remaining -= len(chunk)
                if remaining < 0:
                    raise ValueError("Test snapshot byte limit exceeded")
                writer.write(chunk)
        target.chmod(mode & 0o777)


class TestSandbox:
    def __init__(self, executable="/usr/bin/bwrap"):
        self.executable = Path(executable)

    def command(self, candidate, runner, args):
        return [str(self.executable), "--unshare-user", "--unshare-all", "--disable-userns",
                "--cap-drop", "ALL", "--die-with-parent", "--new-session", "--clearenv",
                "--ro-bind", "/usr", "/usr", "--tmpfs", "/usr/local",
                "--ro-bind", "/etc/ssl/openssl.cnf", "/etc/ssl/openssl.cnf",
                "--symlink", "usr/bin", "/bin", "--symlink", "usr/lib", "/lib",
                "--symlink", "usr/lib64", "/lib64", "--proc", "/proc", "--dev", "/dev",
                "--size", str(512 * 1024 * 1024), "--tmpfs", "/tmp", "--dir", "/tmp/home",
                "--ro-bind", str(candidate), "/candidate", "--ro-bind", str(runner), "/test-runner",
                "--setenv", "HOME", "/tmp/home", "--setenv", "TMPDIR", "/tmp",
                "--setenv", "PATH", "/usr/bin:/bin", "--setenv", "LANG", "C.UTF-8",
                "--setenv", "GIT_CONFIG_NOSYSTEM", "1", "--setenv", "GIT_CONFIG_GLOBAL", "/dev/null",
                "--setenv", "GIT_TERMINAL_PROMPT", "0", "--chdir", "/candidate", "--", "/test-runner", *args]

    def preflight(self, parent, run):
        with tempfile.TemporaryDirectory(prefix="test-preflight-", dir=parent) as raw:
            root = Path(raw)
            candidate = root / "candidate"
            candidate.mkdir()
            check = root / "runner"
            check.write_text(
                "#!/usr/bin/python3 -I\n"
                "import os, pathlib, sys\n"
                "assert not pathlib.Path(sys.argv[1]).exists()\n"
                "assert all(os.readlink('/proc/self/ns/' + k) != n for k, n in "
                "zip(('net', 'pid', 'mnt', 'user'), sys.argv[2:]))\n"
                "try:\n"
                "    pathlib.Path('/candidate/probe').touch()\n"
                "except OSError:\n"
                "    pathlib.Path('/tmp/home/probe').touch()\n"
                "    print('AGENTSETU_TEST_SANDBOX_READY')\n"
                "else:\n"
                "    raise SystemExit(1)\n", encoding="utf-8")
            check.chmod(0o700)
            namespace_ids = [os.readlink(f"/proc/self/ns/{kind}") for kind in ("net", "pid", "mnt", "user")]
            code, output = run(self.command(candidate, check, [str(check), *namespace_ids]), root, {}, 15)
            if (code, output) != (0, b"AGENTSETU_TEST_SANDBOX_READY\n") or (candidate / "probe").exists():
                raise ValueError("Test runner OS isolation preflight failed")

    def run(self, host, timeout):
        deadline = time.monotonic() + timeout

        def remaining():
            if host.stop.is_set():
                raise InterruptedError("stop requested")
            seconds = deadline - time.monotonic()
            if seconds <= 0:
                raise TimeoutError("test snapshot deadline")
            return seconds

        with tempfile.TemporaryDirectory(prefix="test-candidate-", dir=host.state_dir) as raw:
            candidate = Path(raw)
            names = host.git("ls-files", "--cached", "--others", "--exclude-standard", "-z",
                             timeout=min(20, remaining()), stop=host.stop.is_set)
            snapshot(host.workspace, candidate, names, remaining)
            return host.runner(self.command(candidate, host.tests[0], host.tests[1:]), candidate,
                               {}, remaining(), host.stop.is_set)
