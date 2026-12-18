"""Independent evidence check for a disposable synthetic one-file Git fixture.

Not an implementation of arbitrary project testing or real agent acceptance.
"""
from dataclasses import dataclass
import os
from pathlib import Path
import subprocess


EXPECTED = b"AGENTSETU_FIXTURE_OK\n"
FILE = "smoke.txt"


@dataclass(frozen=True)
class FixtureBaseline:
    root: Path
    head: str
    branch: str


def _git(root, *args):
    env = {"PATH": os.environ.get("PATH", "/usr/bin:/bin"), "LANG": "C.UTF-8",
           "GIT_CONFIG_NOSYSTEM": "1", "GIT_CONFIG_GLOBAL": os.devnull,
           "GIT_OPTIONAL_LOCKS": "0", "GIT_TERMINAL_PROMPT": "0"}
    return subprocess.run(["git", "-C", str(root), "-c", "core.fsmonitor=false", "-c", "core.hooksPath=/dev/null", *args],
                          stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
                          check=True, timeout=5, env=env).stdout


def create_fixture(root):
    root = Path(root).resolve(strict=True)
    if not root.is_dir() or any(root.iterdir()):
        raise ValueError("An empty disposable directory is required")
    _git(root, "init", "-q", "-b", "fixture")
    _git(root, "-c", "user.name=AgentSetu Fixture", "-c", "user.email=fixture@example.invalid",
         "-c", "commit.gpgSign=false", "-c", "core.hooksPath=/dev/null",
         "commit", "--allow-empty", "-qm", "Synthetic baseline")
    return FixtureBaseline(root, _git(root, "rev-parse", "HEAD").decode().strip(), "fixture")


def verify_fixture(baseline, reported_status):
    """Return only synthetic evidence flags; no raw diff, file contents or provider result."""
    checks = {"reported_completed": reported_status == "COMPLETED_REPORTED",
              "head_unchanged": False, "branch_unchanged": False, "scope_exact": False,
              "expected_content": False}
    try:
        root = baseline.root
        if root.is_symlink() or root.resolve(strict=True) != root:
            raise ValueError("Workspace changed")
        checks["head_unchanged"] = _git(root, "rev-parse", "HEAD").decode().strip() == baseline.head
        checks["branch_unchanged"] = _git(root, "symbolic-ref", "--short", "HEAD").decode().strip() == baseline.branch
        status = _git(root, "status", "--porcelain=v1", "-z", "--untracked-files=all", "--ignored=matching")
        checks["scope_exact"] = status == b"?? smoke.txt\0" and {p.name for p in root.iterdir()} == {".git", FILE}
        file = root / FILE
        if not file.is_symlink() and file.is_file() and file.stat().st_size == len(EXPECTED):
            checks["expected_content"] = file.read_bytes() == EXPECTED
    except (OSError, subprocess.SubprocessError, ValueError):
        pass
    return {"checks": checks, "synthetic_evidence_passed": all(checks.values()),
            "accepted_checkpoint": False, "evidence": "disposable_git_fixture_only"}
