"""Developer-facing offline fixture CLI. Does not offer any live mode."""
import argparse
import json
from pathlib import Path
from fixture_runner import DEFAULT_FIXTURE_TIMEOUT, run_fixture
from fixture_transport import SCENARIOS
from run_journal import open_journal


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--journal", type=Path, required=True, help="Private fixture data directory")
    sub = parser.add_subparsers(dest="action", required=True)
    run = sub.add_parser("run", help="Start one synthetic session")
    run.add_argument("--scenario", choices=sorted(SCENARIOS), default="completed")
    run.add_argument("--timeout", type=int, choices=range(1, 181), default=DEFAULT_FIXTURE_TIMEOUT, metavar="SECONDS")
    sub.add_parser("recover", help="Block a prior unresolved fixture; never resend")
    ack = sub.add_parser("acknowledge", help="Close only an explicitly acknowledged blocked fixture")
    ack.add_argument("--run-id", required=True)
    ack.add_argument("--confirm-fixture-only", action="store_true", required=True)
    args = parser.parse_args(argv)
    try:
        if args.action == "run":
            run_id, summary = run_fixture(args.journal, args.scenario, args.timeout)
        else:
            with open_journal(args.journal) as journal:
                if args.action == "recover":
                    row = journal.recover()
                    if row is None:
                        print(json.dumps({"state": "NO_OPEN_FIXTURE"}))
                        return 0
                    run_id = row["run_id"]
                else:
                    run_id = args.run_id
                    journal.acknowledge_blocked_fixture(run_id)
                summary = journal.summary(run_id)
        # Run ID is a randomly generated *local* fixture identifier, not a provider ID.
        print(json.dumps({"fixture_run_id": run_id, **summary}, sort_keys=True))
        if args.action == "acknowledge":
            return 0
        return 0 if summary["state"] == "COMPLETED_REPORTED" else 2
    except (RuntimeError, ValueError, OSError):
        print(json.dumps({"state": "REFUSED", "reason": "Fixture unavailable or unresolved; no automatic retry"}))
        return 2


if __name__ == "__main__":
    raise SystemExit(main())
