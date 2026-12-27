# Root build-plugin dependency remediation

The expanded audit of branch commit `56481f722412a4b78f496b1673572563eb317f3b` found no OSV matches across 169 app runtime/test coordinates. It did find eight advisory IDs across six coordinates in the separately resolved 124-coordinate root buildscript classpath, in [Phase 1 CI](https://github.com/rsssss00123654-web/AgentSetu/actions/runs/52059268162/job/160969205823). Stable and Core unsigned build audit jobs also refused to advance; their packaged notices matched the generated resource bytes. JVM results: 2022 tests, zero failures/errors, one skipped.

The generated root buildscript (not the APK dependency graph) now forces these candidate remediation versions, leaving the exact vendored baseline untouched:

| Module | Previously resolved | Candidate pin | Advisory |
|---|---|---|---|
| com.google.guava:guava | 33.4.0-jre | 33.7.2-jre | [GHSA-xxph-c9ww-hj94](https://github.com/advisories/GHSA-xxph-c9ww-hj94); [JRE release](https://github.com/google/guava/releases/tag/v33.7.2) |
| org.apache.commons:commons-lang3 | 3.16.0 | 3.18.0 | [GHSA-j288-q9x7-2f5v](https://github.com/advisories/GHSA-j288-q9x7-2f5v) |
| org.bitbucket.b_c:jose4j | 0.9.5 | 0.9.6 | [GHSA-3677-xxcr-wjqv](https://github.com/advisories/GHSA-3677-xxcr-wjqv) |
| org.bouncycastle:bcpkix-jdk18on | 1.80.2 | 1.85 | [GHSA-wg6q-6289-32hp](https://github.com/advisories/GHSA-wg6q-6289-32hp) |
| org.bouncycastle:bcprov-jdk18on | 1.80.2 | 1.85 | [GHSA-9pwp-9qqc-pr26](https://github.com/advisories/GHSA-9pwp-9qqc-pr26), [GHSA-cggx-vw4r-j93f](https://osv.dev/vulnerability/GHSA-cggx-vw4r-j93f), [GHSA-qp49-qgx5-5m26](https://github.com/advisories/GHSA-qp49-qgx5-5m26) |
| org.bouncycastle:bcutil-jdk18on | Align with provider/PKIX | 1.85 | Alignment; no separate match reported |
| org.jdom:jdom2 | 2.0.6 | 2.0.6.1 | [GHSA-2363-cqg2-863c](https://github.com/advisories/GHSA-2363-cqg2-863c) |

No advisory is ignored or allowlisted. Exact root classpath inventory, license metadata, online OSV, Android tests, lint, unsigned APK packaging and notices must pass again on the new commit. The candidate pins are not yet verified as the resolved versions and must not be treated as clearance. Gradle's embedded runtime and CI action distributions are outside this Maven classpath inventory. Owner device acceptance, security review and legal review remain required; no signing/publishing was authorized.
