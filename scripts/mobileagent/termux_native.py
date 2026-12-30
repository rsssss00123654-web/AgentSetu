"""Native Termux isolation. Install with the reviewed relay and scoped_writes.py.

A compatible kernel/bubblewrap is mandatory; no same-UID test fallback.
The owner-configured CLI itself still requires its separate native sandbox.
"""
import os
from pathlib import Path
import stat
import sys
import tempfile
import time

TEST_TMP_BYTES = 128 * 1024 * 1024
MAX_SNAPSHOT_BYTES = 256 * 1024 * 1024
MAX_SNAPSHOT_FILES = 20_000


def require(ok):
    if not ok:
        raise ValueError("native Termux isolation unavailable")


def copy_candidate(work, candidate, names, deadline):
    paths = set(names.split("\0")) - {""}
    require(len(paths) <= MAX_SNAPSHOT_FILES)
    remaining = MAX_SNAPSHOT_BYTES
    for entry in sorted(paths):
        require(time.monotonic() < deadline)
        path = Path(entry)
        require(not path.is_absolute() and path.parts and not any(p in (".git", "..") for p in path.parts))
        source = work / path
        require(source.resolve() == source)
        try:
            info = source.lstat()
        except FileNotFoundError:
            continue
        require(stat.S_ISREG(info.st_mode) and info.st_nlink == 1 and info.st_size <= remaining)
        target = candidate / path
        target.parent.mkdir(parents=True, exist_ok=True)
        with source.open("rb") as reader, target.open("xb") as writer:
            while data := reader.read(1024 * 1024):
                require(time.monotonic() < deadline)
                remaining -= len(data)
                require(remaining >= 0)
                writer.write(data)
        target.chmod(info.st_mode & 0o777)


class NativeTermux:
    def __init__(self, root, work, binary_dir):
        self.root = root
        self.work = work
        self.prefix = Path(binary_dir).parent.resolve(strict=True)
        self.bwrap = (Path(binary_dir) / "bwrap").resolve(strict=True)
        require(self.bwrap.is_file() and os.access(self.bwrap, os.X_OK) and not self.bwrap.is_relative_to(work))
        require(not self.prefix.is_relative_to(work) and not work.is_relative_to(self.prefix))

    def test_command(self, candidate, runner, args):
        # Minimal system and Termux runtime, never mount HOME, owner CLI auth,
        # workspace .git, Android private app state or shared external storage.
        command = [str(self.bwrap), "--unshare-user", "--unshare-all", "--disable-userns",
                   "--cap-drop", "ALL", "--die-with-parent", "--new-session", "--clearenv",
                   "--proc", "/proc", "--dev", "/dev"]
        for system in ("/system", "/apex", "/vendor", "/linkerconfig"):
            if Path(system).is_dir():
                command += ["--ro-bind", system, system]
        for child in ("bin", "lib", "libexec", "share"):
            runtime = self.prefix / child
            if runtime.is_dir():
                require(runtime.resolve() == runtime)
                command += ["--ro-bind", str(runtime), str(runtime)]
        command += ["--size", str(TEST_TMP_BYTES), "--tmpfs", "/tmp", "--dir", "/tmp/home",
                    "--ro-bind", str(candidate), "/candidate", "--ro-bind", str(runner), "/test-runner",
                    "--setenv", "HOME", "/tmp/home", "--setenv", "TMPDIR", "/tmp",
                    "--setenv", "PATH", str(self.prefix / "bin"), "--setenv", "LANG", "C.UTF-8",
                    "--setenv", "GIT_CONFIG_NOSYSTEM", "1", "--setenv", "GIT_CONFIG_GLOBAL", "/dev/null",
                    "--setenv", "GIT_TERMINAL_PROMPT", "0", "--remount-ro", "/dev", "--remount-ro", "/",
                    "--chdir", "/candidate", "--", "/test-runner", *args]
        return command

    def preflight(self, run):
        # Real effects, not a version string or simulated success. A missing
        # namespace feature, mount size or executable refuses the relay.
        with tempfile.TemporaryDirectory(prefix="native-preflight-", dir=self.root) as raw:
            root = Path(raw)
            candidate = root / "candidate"; candidate.mkdir()
            secret = root / "outside"; secret.write_text("private fixture")
            runner = root / "probe"
            runner.write_text(f"#!{sys.executable} -I\n" + """
import os, pathlib, sys
assert not pathlib.Path(sys.argv[1]).exists()
assert all(os.readlink('/proc/self/ns/' + k) != n for k, n in
           zip(('net', 'pid', 'mnt', 'user'), sys.argv[2:]))
try:
    pathlib.Path('/candidate/probe').touch()
except OSError:
    pass
else:
    raise SystemExit(2)
s = os.statvfs('/tmp')
assert s.f_blocks * s.f_frsize <= 128 * 1024 * 1024
try:
    pathlib.Path('/unbounded').touch()
except OSError:
    pass
else:
    raise SystemExit(3)
pathlib.Path('/tmp/home/probe').write_text('fixture')
print('AGENTSETU_TERMUX_NATIVE_READY')
""")
            runner.chmod(0o700)
            namespaces = [os.readlink(f"/proc/self/ns/{key}") for key in ("net", "pid", "mnt", "user")]
            code, output = run(self.test_command(candidate, runner, [str(secret), *namespaces]), root, 15, env={})
            require(code == 0 and output == "AGENTSETU_TERMUX_NATIVE_READY\n" and not (candidate / "probe").exists())

    def developer(self, approved, runtime, command):
        from scoped_writes import validated_roots, wrapped_command, require_persistent_quota
        require_persistent_quota(self.work, runtime[0], self.root.resolve(strict=True))
        validated_roots(self.work, approved)
        return wrapped_command(self.work, approved, runtime, command, bwrap=self.bwrap, bounded_runtime=runtime[-1], persistent_runtime=runtime[0])

    def preflight_developer(self):
        from scoped_writes import preflight
        preflight(self.root, bwrap=self.bwrap)

    def run_tests(self, run, git, runner, args, deadline, file_limit):
        with tempfile.TemporaryDirectory(prefix="test-candidate-", dir=self.root) as raw:
            candidate = Path(raw)
            names = git(self.work, "ls-files", "--cached", "--others", "--exclude-standard", "-z")
            copy_candidate(self.work, candidate, names, deadline)
            remaining = deadline - time.monotonic()
            require(remaining > 0)
            return run(self.test_command(candidate, runner, args), candidate, remaining, env={},
                       file_limit=file_limit)
