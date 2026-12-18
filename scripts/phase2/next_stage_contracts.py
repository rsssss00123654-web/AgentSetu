"""Pure request/verification contracts for later owner-authorized host tests.

No transport, token, subprocess or live action. The disposable workspace-write
and persistent-thread resume stages remain disabled until actual read-only and
native sandbox evidence is reviewed. These builders are not authorization.
"""
from dataclasses import dataclass
from pathlib import PurePosixPath

from authorized_probe import PROVIDER
from protocol_session import ProtocolSession


@dataclass(frozen=True)
class HostTestGate:
    readonly_completed: bool
    native_sandbox_verified: bool
    approved_disposable_host: bool
    workspace: str
    model: str

    def validate(self):
        if not (self.readonly_completed is True and self.native_sandbox_verified is True
                and self.approved_disposable_host is True):
            raise PermissionError("Actual read-only, sandbox and owner evidence required")
        # Scope validation only: host proof must come from the later authorized evaluation.
        ProtocolSession(self.workspace, lambda: 0, model=self.model, provider=PROVIDER)


def scoped_write_policy(workspace):
    path = PurePosixPath(workspace)
    if not path.is_absolute() or str(path) != workspace or ".." in path.parts or workspace == "/":
        raise ValueError("Invalid disposable workspace")
    return {"type": "workspaceWrite", "writableRoots": [workspace], "networkAccess": False,
            "excludeTmpdirEnvVar": True, "excludeSlashTmp": True}


def build_write_turn(gate, thread_id, attempt, *, first_evidence_failed=False):
    """Return one fixed task/correction RPC parameter object; no send and no authority."""
    gate.validate()
    if not ProtocolSession._valid_id(thread_id) or type(attempt) is not int or attempt not in (1, 2):
        raise ValueError("Invalid task identity or correction limit")
    if attempt == 2 and first_evidence_failed is not True:
        raise PermissionError("Correction requires independently recorded first failure")
    if attempt == 1:
        text = "In the disposable repository create only smoke.txt with exactly AGENTSETU_FIXTURE_OK followed by a newline. No other changes, network, commits or pushes."
    else:
        text = "Correct only smoke.txt to exactly AGENTSETU_FIXTURE_OK followed by a newline. Do not change anything else. No network, commits or pushes."
    return {"threadId": thread_id, "cwd": gate.workspace, "model": gate.model,
            "approvalPolicy": "never", "sandboxPolicy": scoped_write_policy(gate.workspace),
            "input": [{"type": "text", "text": text}]}


def check_write_policy(policy, workspace):
    """Reject extra writable roots, tmp writes and network; actual host enforcement is separate."""
    expected = scoped_write_policy(workspace)
    return (isinstance(policy, dict) and policy == expected
            and policy["networkAccess"] is False
            and policy["excludeTmpdirEnvVar"] is True and policy["excludeSlashTmp"] is True)


def build_resume(gate, thread_id, *, ephemeral, prior_status, grant_renewed):
    gate.validate()
    if (ephemeral is not False or prior_status != "idle" or grant_renewed is not True
            or not ProtocolSession._valid_id(thread_id)):
        raise PermissionError("Resume requires known idle persistent thread and fresh auth")
    return {"threadId": thread_id, "cwd": gate.workspace, "sandbox": "read-only",
            "approvalPolicy": "never", "model": gate.model, "modelProvider": PROVIDER,
            "excludeTurns": True}


def check_resume_response(response, gate, thread_id):
    try:
        gate.validate()
        thread = response["thread"]
        return (response["cwd"] == gate.workspace and response["model"] == gate.model
                and response["modelProvider"] == PROVIDER and response["approvalPolicy"] == "never"
                and response["sandbox"] == {"type": "readOnly", "networkAccess": False}
                and thread["id"] == thread_id and thread["cwd"] == gate.workspace
                and thread["modelProvider"] == PROVIDER and thread["ephemeral"] is False
                and thread["status"]["type"] == "idle")
    except (KeyError, TypeError, ValueError, PermissionError):
        return False


def checkpoint_precheck(evidence, reported_status, *, owner_reviewed):
    """Synthetic evidence cannot itself become a real checkpoint."""
    checks = evidence.get("checks", {}) if isinstance(evidence, dict) else {}
    names = {"reported_completed", "head_unchanged", "branch_unchanged", "scope_exact", "expected_content"}
    fixture_passed = (reported_status == "COMPLETED_REPORTED" and isinstance(checks, dict) and set(checks) == names
                      and all(value is True for value in checks.values())
                      and evidence.get("synthetic_evidence_passed") is True)
    return {"synthetic_evidence_passed": fixture_passed,
            "owner_reviewed": owner_reviewed is True, "accepted_checkpoint": False,
            "requires_live_independent_evidence": True}
