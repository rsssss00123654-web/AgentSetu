# Google Play Protect review preparation

The owner reported the warning "App blocked to protect your device" and sensitive data access on a signed Mobile Agent release. Google's [developer guidance](https://developers.google.com/android/play-protect/warning-dev-guidance) explains that internet-sideloaded apps declaring particular sensitive capabilities (including accessibility) may be blocked. The warning is not proof of malware or a source-code diagnosis. A signed APK plus emulator CI does not establish Play Protect approval.

## Review evidence (complete after CI and signed release)
- Package: `io.github.rsssss00123654_web.agentsetu.mobileagent`.
- Exact release URL, version, source commit and SHA-256 from the release assets.
- Public source and privacy disclosures; signer certificate fingerprint (not the private key).
- Screenshot of the exact warning, Android/OEM version, stock installer result and release hash.
- Demonstrate explicit opt-in, selected apps, visible STOP, lock/secure screen refusal, sensitive app denial and cancellation. Show supervised mode and automatic coding relay separately using synthetic data; demonstrate no background screen collection. Document remote work may continue after STOP.
- Demonstrate manual text minimization and bounded provider transmission; disclose that selected conversation content and task reports may be shared with configured AI destinations. Screenshot pixels are not sent; capture checks honor OS rejection.
- Confirm provider authorization and review applicable accessibility and unwanted-software policies; general automation is not a disability accessibility tool.

## Submission
The owner can submit truthful review evidence through the official [Play Protect appeal guidance](https://support.google.com/work/android/answer/15162069) if eligible. Do not submit credentials, private signing material, real court records, or private conversation screenshots. Do not claim a review is submitted or approved until Google confirms it. Approval is not guaranteed and the Mobile Agent may remain blocked. Do not disable Play Protect or use alternate package identity or installation channels to evade the block.

Core remains a separate lower-permission app without phone automation.
