"""Independent evidence check for a disposable synthetic one-file Git fixture.

Not an implementation of arbitrary project testing or real agent acceptance.
"""
from dataclasses import dataclass
import hashlib
import os
import stat
from pathlib import Path
import subprocess


EXPECTED = b"AGENTSETU_FIXTURE_OK\n"
FILE = "smoke.txt"


@dataclass(frozen=True)
class FixtureBaseline:
    root: Path
    head: str
    branch: str
    metadata: tuple


def _git(root, *args):
    env = {"PATH": os.environ.get("PATH", "/usr/bin:/bin"), "LANG": "C.UTF-8",
           "GIT_CONFIG_NOSYSTEM": "1", "GIT_CONFIG_GLOBAL": os.devnull,
           "GIT_OPTIONAL_LOCKS": "0", "GIT_TERMINAL_PROMPT": "0"}
    return subprocess.run(["git", "-C", str(root), "-c", "core.fsmonitor=false", "-c", "core.hooksPath=/dev/null", *args],
                          stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
                          check=True, timeout=5, env=env).stdout


def _metadata_snapshot(root):
    """Bound the disposable .git tree, refuse links/special files and hash every file.
    
    Inspect only a quiescent local fixture. Not a concurrent hostile-workspace sandbox.
    """
    git = root / ".git"
    if git.is_symlink() or not git.is_dir():
        raise ValueError("Unexpected Git directory")
    entries = []
    total = 0
    for directory, dirs, files in os.walk(git, followlinks=False):
        for name in sorted(dirs + files):
            path = Path(directory) / name
            info = path.lstat()
            rel = path.relative_to(git).as_posix()
            if len(entries) >= 1024 or path.is_symlink():
                raise ValueError("Unexpected Git metadata")
            if stat.S_ISDIR(info.st_mode):
                entries.append((rel, "dir", info.st_mode))
                continue
            if not stat.S_ISREG(info.st_mode) or info.st_nlink != 1:
                raise ValueError("Unexpected Git metadata file")
            total += info.st_size
            if total > 4 * 1024 * 1024:
                raise ValueError("Git metadata exceeds fixture bound")
            with path.open("rb") as f:
                digest = hashlib.file_digest(f, "sha256").hexdigest()
            entries.append((rel, digest, info.st_mode))
    return tuple(sorted(entries))


def create_fixture(root):
    root = Path(root).resolve(strict=True)
    if not root.is_dir() or any(root.iterdir()):
        raise ValueError("An empty disposable directory is required")
    _git(root, "init", "-q", "-b", "fixture")
    _git(root, "-c", "user.name=AgentSetu Fixture", "-c", "user.email=fixture@example.invalid",
         "-c", "commit.gpgSign=false", "-c", "core.hooksPath=/dev/null",
         "commit", "--allow-empty", "-qm", "Synthetic baseline")
    return FixtureBaseline(root, _git(root, "rev-parse", "HEAD").decode().strip(), "fixture", _metadata_snapshot(root))


def verify_fixture(baseline, reported_status):
    """Return only synthetic evidence flags; no raw diff, file contents or provider result."""
    checks = {"reported_completed": reported_status == "COMPLETED_REPORTED",
              "head_unchanged": False, "branch_unchanged": False, "scope_exact": False,
              "expected_content": False}
    try:
        root = baseline.root
        if root.is_symlink() or root.resolve(strict=True) != root:
            raise ValueError("Workspace changed")
        # Never invoke Git after the simulated agent had access. Even Git status can
        # read repository-controlled config. Exact metadata equality is stricter
        # than separate HEAD/branch checks, and rejects benign .git updates too.
        metadata_unchanged = _metadata_snapshot(root) == baseline.metadata
        checks["head_unchanged"] = metadata_unchanged
        checks["branch_unchanged"] = metadata_unchanged
        checks["scope_exact"] = metadata_unchanged and {p.name for p in root.iterdir()} == {".git", FILE}
        file = root / FILE
        info = file.lstat()
        if stat.S_ISREG(info.st_mode) and info.st_nlink == 1 and info.st_size == len(EXPECTED):
            checks["expected_content"] = file.read_bytes() == EXPECTED
    except (OSError, subprocess.SubprocessError, ValueError):
        pass
    return {"checks": checks, "synthetic_evidence_passed": all(checks.values()),
            "accepted_checkpoint": False, "evidence": "disposable_git_fixture_only"}
