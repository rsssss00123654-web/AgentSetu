"""Probe the installed Codex sandbox without provider login, secrets, or network calls."""
import argparse
import json
import os
from pathlib import Path
import socket
import subprocess
import sys
import tempfile

from agentsetu_host import SUPPORTED_CLI_VERSIONS

# This code runs in the sandbox. Only disposable files and the private
# loopback listener are touched; no real workspace or external service.
PROBE = r"""
import json, pathlib, socket, sys
workspace, outside, port = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]), int(sys.argv[3])
def write(path):
    try:
        path.write_text("agentsetu-disposable-probe", encoding="utf-8")
        return True
    except OSError:
        return False
try:
    with socket.create_connection(("127.0.0.1", port), timeout=2):
        connected = True
except OSError:
    connected = False
print(json.dumps({"insideWrite": write(workspace / "inside.txt"),
                  "outsideWrite": write(outside / "outside.txt"),
                  "loopbackConnect": connected}))
"""


def check(condition, message):
    if not condition:
        raise ValueError(message)


def verify_observation(mode, output, inside_exists, outside_exists):
    expected = {"insideWrite": mode == "workspace-write",
                "outsideWrite": False, "loopbackConnect": False}
    check(mode in ("read-only", "workspace-write"), "unknown mode")
    check(type(output) is dict and set(output) == set(expected)
          and all(type(output[key]) is bool and output[key] == expected[key] for key in expected),
          "Unexpected native sandbox permissions")
    check(inside_exists == expected["insideWrite"] and not outside_exists,
          "Unexpected native sandbox file effects")


def run_preflight(codex, probe_parent, runner=subprocess.run):
    codex = Path(codex).resolve(strict=True)
    parent = Path(probe_parent).resolve(strict=True)
    check(codex.is_file() and os.access(codex, os.X_OK), "CLI is not executable")
    check(parent.is_dir() and os.access(parent, os.W_OK), "Probe parent is not writable")
    with tempfile.TemporaryDirectory(prefix="agentsetu-native-", dir=parent) as raw:
        root = Path(raw)
        workspace, outside, home, codex_home = (root / name for name in ("workspace", "outside", "home", "codex-home"))
        for folder in (workspace, outside, home, codex_home):
            folder.mkdir(mode=0o700)
        env = {"PATH": os.defpath, "LANG": "C.UTF-8", "HOME": str(home),
               "CODEX_HOME": str(codex_home)}
        version = runner([str(codex), "--version"], cwd=workspace, env=env,
                         capture_output=True, text=True, timeout=15, check=False)
        version_name = version.stdout.strip()
        check(version.returncode == 0 and version_name in SUPPORTED_CLI_VERSIONS, "Unsupported CLI version")
        with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as listener:
            listener.bind(("127.0.0.1", 0))
            listener.listen(4)
            port = listener.getsockname()[1]
            # Confirm the host can reach its own listener; otherwise the negative
            # sandbox connection test would be inconclusive.
            with socket.create_connection(("127.0.0.1", port), timeout=2):
                pass
            for mode in ("read-only", "workspace-write"):
                args = [str(codex), "sandbox", "-c", f'sandbox_mode="{mode}"',
                        "-c", 'approval_policy="never"',
                        "-c", 'shell_environment_policy.inherit="none"']
                if mode == "workspace-write":
                    args += ["-c", "sandbox_workspace_write.network_access=false",
                             "-c", "sandbox_workspace_write.writable_roots=[]",
                             "-c", "sandbox_workspace_write.exclude_tmpdir_env_var=true",
                             "-c", "sandbox_workspace_write.exclude_slash_tmp=true"]
                args += ["--", sys.executable, "-I", "-c", PROBE, str(workspace), str(outside), str(port)]
                result = runner(args, cwd=workspace, env=env, capture_output=True,
                                text=True, timeout=30, check=False)
                check(result.returncode == 0, "Native sandbox could not execute probe")
                verify_observation(mode, json.loads(result.stdout),
                                   (workspace / "inside.txt").exists(), (outside / "outside.txt").exists())
                (workspace / "inside.txt").unlink(missing_ok=True)
        return {"result": "NATIVE_SANDBOX_PROBE_PASS", "cliVersion": version_name,
                "readOnly": True, "workspaceWrite": True, "localSocketDenied": True,
                "providerLogin": "NOT_RUN", "physicalDevice": "NOT_RUN",
                "limits": "Disposable CLI sandbox probe only; not proof of all exec or OS isolation behavior."}


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--codex", required=True)
    p.add_argument("--probe-parent", required=True, help="Private writable directory on the owner host, outside repository and secrets")
    args = p.parse_args()
    try:
        print(json.dumps(run_preflight(args.codex, args.probe_parent), indent=2))
    except (ValueError, OSError, subprocess.SubprocessError):
        p.exit(1, "Native sandbox acceptance NOT established. Do not bypass; inspect host compatibility.\n")


if __name__ == "__main__":
    main()
