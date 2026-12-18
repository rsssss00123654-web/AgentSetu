# Declared Gradle dependency inventory

Pinned upstream version catalog. This is a direct declaration inventory, not a resolved dependency graph, SBOM, license clearance or vulnerability scan.

| Alias | Coordinate | Declared version | Candidate disposition |
|---|---|---|---|
| compose-bom | androidx.compose:compose-bom | 2026.09.00 | Review / retain if reachable |
| compose-ui | androidx.compose.ui:ui | Compose BOM | Review / retain if reachable |
| compose-foundation | androidx.compose.foundation:foundation | Compose BOM | Review / retain if reachable |
| compose-material3 | androidx.compose.material3:material3 | Compose BOM | Review / retain if reachable |
| compose-ui-text-google-fonts | androidx.compose.ui:ui-text-google-fonts | Compose BOM | Review / retain if reachable |
| activity-compose | androidx.activity:activity-compose | 1.13.0 | Review / retain if reachable |
| fragment | androidx.fragment:fragment | 1.9.1 | Review / retain if reachable |
| coroutines-android | org.jetbrains.kotlinx:kotlinx-coroutines-android | 1.11.0 | Review / retain if reachable |
| coroutines-test | org.jetbrains.kotlinx:kotlinx-coroutines-test | 1.11.0 | Baseline test only |
| serialization-json | org.jetbrains.kotlinx:kotlinx-serialization-json | 1.13.0 | Review / retain if reachable |
| okhttp | com.squareup.okhttp3:okhttp | 5.5.1 | Review / retain if reachable |
| okhttp-mockwebserver | com.squareup.okhttp3:mockwebserver | 5.5.1 | Baseline test only |
| datastore-preferences | androidx.datastore:datastore-preferences | 1.3.0 | Review / retain if reachable |
| lifecycle-runtime | androidx.lifecycle:lifecycle-runtime-ktx | 2.10.0 | Review / retain if reachable |
| lifecycle-service | androidx.lifecycle:lifecycle-service | 2.10.0 | Review / retain if reachable |
| savedstate | androidx.savedstate:savedstate | 1.5.0 | Review / retain if reachable |
| junit | junit:junit | 4.13.2 | Baseline test only |
| exifinterface | androidx.exifinterface:exifinterface | 1.4.2 | Exclude if unrelated feature removed; verify graph and terms |
| osmdroid | org.osmdroid:osmdroid-android | 6.1.20 | Exclude if unrelated feature removed; verify graph and terms |
| sqlite-jdbc | org.xerial:sqlite-jdbc | 3.55.0.0 | Baseline test only |
| window | androidx.window:window | 1.5.0 | Review / retain if reachable |
| play-services-location | com.google.android.gms:play-services-location | 21.4.0 | Exclude if unrelated feature removed; verify graph and terms |
| glance-appwidget | androidx.glance:glance-appwidget | 1.2.0 | Exclude if unrelated feature removed; verify graph and terms |
| glance-material3 | androidx.glance:glance-material3 | 1.2.0 | Exclude if unrelated feature removed; verify graph and terms |
| anthropic-java | com.anthropic:anthropic-java | 3.21.0 | Review / retain if reachable |
| kotlin-reflect | org.jetbrains.kotlin:kotlin-reflect | 2.5.0 | Review / retain if reachable |
| work-runtime | androidx.work:work-runtime-ktx | 2.12.0 | Review / retain if reachable |

## Plugins

- com.android.application: 9.5.3
- org.jetbrains.kotlin.plugin.compose: 2.5.0
- org.jetbrains.kotlin.plugin.serialization: 2.5.0
- com.mikepenz.aboutlibraries.plugin.android: 15.3.0

AboutLibraries is configured; Licenses.kt reads generated resource data. Resolve on JDK17/SDK37 using Gradle wrapper, capture debug/release runtime dependency reports, POM licenses and notices, verify asset provenance and scan vulnerabilities. Google Play Services has separate distribution terms to evaluate. Do not assume all dependencies inherit upstream MIT.
