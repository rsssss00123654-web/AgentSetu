"""Read-only App Server smoke adapter.

Not wired into Android, no CLI token entry, no automatic live invocation.
The caller must supply an app-specific OAuth grant through an approved integration.
Offline tests use an injected synthetic launcher; real verification is deferred.
"""
from contextlib import contextmanager
from dataclasses import dataclass, field
import os
from pathlib import Path
import subprocess
import tempfile
import time

from fixture_transport import FixtureTransport
from protocol_session import ProtocolSession, State
from run_journal import open_journal


PROVIDER = "openai_chatgpt_plan"
PLAN_SCOPE = "chatgpt.tokens.use.direct"
EXPECTED_CLI = "codex-cli 0.172.0-alpha.2"


@dataclass(frozen=True)
class AppGrant:
    """An app-owned authorized grant; never copy another app's credentials."""
    access_token: str = field(repr=False)
    expires_at: int
    scopes: frozenset[str]

    def validate(self, now):
        if (not self.access_token or len(self.access_token) > 32768
                or any(ch.isspace() for ch in self.access_token)
                or self.expires_at <= now + 180 or PLAN_SCOPE not in self.scopes):
            raise ValueError("A fresh app-authorized plan grant is required")


def launch_spec(codex, workspace, home, grant, model, approved, now):
    if approved is not True:
        raise PermissionError("Live verification not authorized")
    grant.validate(now)
    workspace = Path(workspace)
    home = Path(home)
    codex = Path(codex)
    if not all(p.is_absolute() for p in (workspace, home, codex)):
        raise ValueError("Require absolute executable and disposable paths")
    # Validate the selected model without starting a process.
    ProtocolSession(str(workspace), time.monotonic, model=model, provider=PROVIDER)
    args = [str(codex), "app-server", "--listen", "stdio://",
            "-c", 'model_provider="openai_chatgpt_plan"',
            "-c", 'model_providers.openai_chatgpt_plan.name="ChatGPT plan"',
            "-c", 'model_providers.openai_chatgpt_plan.base_url="https://api.openai.com/v1"',
            "-c", 'model_providers.openai_chatgpt_plan.env_key="ACCESS_TOKEN"',
            "-c", 'model_providers.openai_chatgpt_plan.wire_api="responses"',
            "-c", 'model_providers.openai_chatgpt_plan.requires_openai_auth=false',
            "-c", 'model_providers.openai_chatgpt_plan.supports_websockets=false',
            "-c", 'shell_environment_policy.inherit="none"',
            "-c", 'shell_environment_policy.exclude=["ACCESS_TOKEN"]']
    # No inherited key, login, proxy, provider or custom config. Isolated private HOME.
    env = {"PATH": os.defpath, "LANG": "C.UTF-8", "HOME": str(home),
           "CODEX_HOME": str(home / "codex"), "ACCESS_TOKEN": grant.access_token}
    return args, env


@contextmanager
def launch_app_server(args, env, workspace):
    # Verify version without passing the grant to the version probe.
    version_env = {k: v for k, v in env.items() if k != "ACCESS_TOKEN"}
    version = subprocess.run([args[0], "--version"], cwd=workspace, env=version_env,
                             stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
                             timeout=10, check=True).stdout.decode("utf-8").strip()
    if version != EXPECTED_CLI:
        raise RuntimeError("Unsupported CLI version; revalidate protocol schemas")
    process = subprocess.Popen(args, cwd=workspace, env=env, stdin=subprocess.PIPE,
                               stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
    transport = FixtureTransport(process)
    try:
        yield transport
    finally:
        transport.close()


def run_authorized_readonly_probe(codex, grant, model, journal_directory, *,
                                  live_verification_approved=False, timeout=30,
                                  launch=launch_app_server):
    """At most one read-only fixed test, no retries, no real coding or automatic resume."""
    if live_verification_approved is not True:
        raise PermissionError("Live verification not authorized")
    if not 1 <= timeout <= 120:
        raise ValueError("Invalid probe timeout")
    grant.validate(int(time.time()))
    with tempfile.TemporaryDirectory(prefix="agentsetu-readonly-") as tmp:
        workspace = Path(tmp) / "workspace"
        home = Path(tmp) / "home"
        workspace.mkdir(mode=0o700)
        home.mkdir(mode=0o700)
        (home / "codex").mkdir(mode=0o700)
        args, env = launch_spec(codex, workspace, home, grant, model, True, int(time.time()))
        session = ProtocolSession(str(workspace), time.monotonic, timeout, model=model, provider=PROVIDER)
        deadline = time.monotonic() + timeout
        with open_journal(journal_directory, kind="live_readonly") as journal:
            rid = journal.start()
            version = 0
            def persist():
                nonlocal version
                version = journal.record(rid, version, session)
            terminal = (State.BLOCKED, State.COMPLETED_REPORTED, State.FAILED, State.INTERRUPTED)
            try:
                with launch(args, env, workspace) as transport:
                    def send(request):
                        persist()  # durable intent before writes
                        transport.send(request, deadline)
                    send(session.initialize())
                    while session.state not in terminal:
                        if session.state == State.INITIALIZED:
                            send(session.start_thread())
                        elif session.state == State.THREAD_READY:
                            send(session.submit())
                        else:
                            response = session.receive(transport.receive(deadline))
                            persist()
                            if response is not None:
                                transport.send(response, deadline)
            except (OSError, ValueError, EOFError, TimeoutError, subprocess.SubprocessError, RuntimeError):
                if session.state not in terminal:
                    session.disconnected()
                    persist()
            # No raw output or IDs, no accepted checkpoint; disposable workspace was only read-only.
            summary = journal.summary(rid)
            summary["transport_provenance"] = "authorized_unverified_probe" if launch is launch_app_server else "injected_fixture_only"
            if launch is not launch_app_server:
                summary["evidence"] = "injected_fixture_only"
            summary["workspace_empty"] = not any(workspace.iterdir())
            return rid, summary
