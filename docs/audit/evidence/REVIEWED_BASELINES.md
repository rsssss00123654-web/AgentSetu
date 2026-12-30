# Reviewed build and size baseline

The committed coordinate list and APK measurements are extracted from successful
unsigned PR #24 workflow artifacts on head
`23f0cc7cc12f7399c8e61e37be046b8cce21cac4`. Their reports identify the
actual checked-out PR merge commit
`7b070f51d9105331bb94d29262523bb4413f82ff`, not the feature head.

| Variant | Workflow run | Artifact ID | Verified archive SHA-256 | APK bytes |
| --- | --- | --- | --- | ---: |
| Stable | [52602108420](https://github.com/rsssss00123654-web/AgentSetu/actions/runs/52602108420) | 18180855553 | `f39575b1c09286bfad41918503a0705c2e3c5b2f365dff8e6300e60a12b03ef6` | 5405285 |
| Core | [52602108534](https://github.com/rsssss00123654-web/AgentSetu/actions/runs/52602108534) | 18178623305 | `4dc99f7e09d321df59221e1d58e4420edca386b8251f83d862f51ff5333ddfe5` | 5402241 |

The plugin coordinate inventories were byte-identical across the two artifacts
(125 coordinates). The preflight and release audit reject coordinate drift;
the comparison occurs after plugin resolution and is not a pre-resolution
cryptographic verification mechanism. Candidate artifact SHA-256 evidence
identifies actual resolved artifacts, but does not establish independent
publisher authenticity; independently reviewed Maven hashes and full license
clearance are still required. Do not refresh either baseline automatically.

APK metrics compare per-variant DEX, resources, assets, native libraries and
other ZIP groups; growth above the larger of 1 MiB or 20% fails the static
size gate. Intentional growth requires a reviewed baseline change with source
and artifact evidence. These are unsigned archive size measurements, not
startup, RAM, installed-size, runtime reachability or battery measurements.

## Required CI checks for owner configuration

The ten workflows now run without path exclusions on pull requests and main
pushes. The twelve unique job contexts in `required-ci-checks.json` are the
proposed required checks, all of which must succeed on the reviewed SHA.
Stable and Core unsigned build job names are distinct. The offline contract
fixture prevents unintentional path filtering or conditional required jobs.
After the new PR runs successfully, the repository owner must configure and
verify these exact GitHub Actions check contexts on the protected main branch
(or ruleset), require up-to-date branches and independent review, and ensure
unsigned signing/install/publication skips are not required checks. No branch
protection or remote settings were changed by this code. These workflow
triggers deliberately run all ten checks even for documentation-only changes;
the tradeoff is more CI minutes in exchange for no silent scope exclusions.

### Strict plugin lock and reviewed artifact-byte gate

The materialized root build now activates strict buildscript dependency locking
using `phase1/overlay/buildscript-gradle.lockfile`, generated from the same 125
reviewed coordinates. The existing post-resolution comparison stays in place.
The static materialization fixtures check equality for every variant; actual
Gradle resolution and runtime dependency verification still need exact-commit CI.

The selected artifact checksum gate parses both the release runtime and root
buildscript inventories and rejects missing, added, changed, duplicate or
malformed artifact identities. Unsigned PR builds may record
`EVIDENCE_ONLY` if no independently reviewed manifest exists. A production
publication dispatch must supply a reviewed
`docs/audit/evidence/trusted-stable-artifacts.tsv` or
`docs/audit/evidence/trusted-core-artifacts.tsv` for the respective variant.
These files are deliberately absent until an owner obtains and checks hashes
against independent trustworthy publisher/repository evidence. Do not populate
them by copying the candidate output. A manifest match alone is not full
Gradle metadata/signature verification or license clearance.

The release build already enables R8 resource/code shrinking. Static
archive-size comparison is not sufficient evidence to delete retained libraries.

For reproducible physical-device measurements, an owner with a trusted signed
candidate, the matching BUILD.txt and SHA256SUMS.txt, and an idle disposable
physical ARM64 device can run the separate
`scripts/phase4/device_performance.py --help`. The script verifies the exact
already-installed APK, requires explicit permission to stop/restart only
AgentSetu, and records three launch-time and PSS samples, not raw dumps or
device identifiers. It does not install, sign, sign in, collect energy or
measure data-directory storage. No physical measurement was run for this change.
