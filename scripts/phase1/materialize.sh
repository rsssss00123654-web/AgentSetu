#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
baseline="$(realpath "${1:?pass a pristine prepared baseline directory}")"
# Never mutate the vendored source or the AgentSetu repository in place.
case "$baseline" in
  "$root"|"$root/vendor/openphoneuse"|"$root/vendor/openphoneuse/"*) echo "Use a separate build directory" >&2; exit 1 ;;
esac
if [[ -e "$baseline/.git" ]]; then
  test "$(git -C "$baseline" rev-parse HEAD)" = de9fb5dd645c2c9c1ef338f6e4e2f95019bb44ad
  test -z "$(git -C "$baseline" status --porcelain)"
else
  python3 "$root/scripts/phase1/vendored_baseline.py" verify "$baseline"
fi
# Explicitly modify only this disposable checkout; no upstream push.
cp -a "$root/phase1/overlay/." "$baseline/"
python3 - "$baseline" <<'PY'
from pathlib import Path
import hashlib
import sys
r=Path(sys.argv[1])
# Gradle's independently published release fingerprints. Verify the wrapper
# before execution and pin the ZIP checksum for fresh distribution downloads.
wrapper=r/'gradle/wrapper/gradle-wrapper.jar'
if hashlib.sha256(wrapper.read_bytes()).hexdigest() != '621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8':
 raise ValueError('Gradle 9.9.4 wrapper SHA-256 mismatch')
props=r/'gradle/wrapper/gradle-wrapper.properties'
s=props.read_text()
if 'distributionUrl=https\\://services.gradle.org/distributions/gradle-9.9.4-bin.zip\n' not in s or 'distributionSha256Sum=' in s:
 raise ValueError('Unexpected Gradle wrapper distribution configuration')
props.write_text(s+'distributionSha256Sum=b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b\n')
p=r/'app/build.gradle.kts'; s=p.read_text()
assert s.count('\nandroid {')==1
s=s.replace('\nandroid {','\napply(from = "agentsetu-dependency-locking.gradle.kts")\n\nandroid {',1)
for a,b in [('applicationId = "com.phoneuse"','applicationId = "io.github.rsssss00123654_web.agentsetu"'),('versionCode = 10','versionCode = 1'),('versionName = "0.0.10"','versionName = "0.1.0-dev"')]:
 assert a in s,a
 s=s.replace(a,b)
# Release packaging never loads signing credentials. Dedicated release jobs
# use apksigner on the resulting unsigned artifact.
import_line = 'import java.util.Properties\n\n'
assert s.startswith(import_line)
s = s.removeprefix(import_line)
start = s.index('    // The release key stays outside the repository:')
end = s.index('    buildTypes {', start)
s = s[:start] + s[end:]
old = '            signingConfig = signingConfigs.findByName("release")'
assert s.count(old) == 1
s = s.replace(old, '            signingConfig = null')
old = '    buildTypes {\n'
assert s.count(old) == 1
p.write_text(s.replace(old, '''    buildTypes {
        if (providers.gradleProperty("agentsetuUnsignedDebug").orNull == "true") {
            getByName("debug").signingConfig = null
        }
'''))
# Remediate actual OSV matches in the root buildscript classpath, not the APK.
# Resolve aligned Bouncy Castle modules together; keep exact versions until
# the full Android build and plugin audit verify compatibility.
p=r/'build.gradle.kts';s=p.read_text()
assert s.startswith('plugins {\n')
p.write_text('''buildscript {
    dependencyLocking {
        lockMode.set(org.gradle.api.artifacts.dsl.LockMode.STRICT)
    }
    configurations.named("classpath") {
        resolutionStrategy.activateDependencyLocking()
        resolutionStrategy.force(
            "com.google.guava:guava:33.7.2-jre",
            "org.apache.commons:commons-lang3:3.18.0",
            "org.bitbucket.b_c:jose4j:0.9.6",
            "org.bouncycastle:bcpkix-jdk18on:1.85",
            "org.bouncycastle:bcprov-jdk18on:1.85",
            "org.bouncycastle:bcutil-jdk18on:1.85",
            "org.jdom:jdom2:2.0.6.1",
        )
    }
}

''' + s)
p=r/'settings.gradle.kts';s=p.read_text().replace('rootProject.name = "PhoneUse"','rootProject.name = "AgentSetu"')
# Resolve the already pinned Compose plugin implementation directly from its
# official artifact instead of relying on a repeatedly unavailable marker.
old='pluginManagement {\n'
assert s.count(old)==1
s=s.replace(old,'''pluginManagement {
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "org.jetbrains.kotlin.plugin.compose" && requested.version == "2.5.0") {
                useModule("org.jetbrains.kotlin:compose-compiler-gradle-plugin:2.5.0")
            }
        }
    }
''')
# Kotlin compiler plugins are not Google Maven artifacts. Do not query Google
# for their coordinates (which can cache negative/transient responses before
# the actual Maven Central repository is tried). Keep official repositories.
old='    repositories {\n        google()\n        mavenCentral()\n        gradlePluginPortal()\n    }'
assert s.count(old)==1
s=s.replace(old,'''    repositories {
        google {
            content {
                excludeGroup("org.jetbrains.kotlin")
                excludeGroup("org.jetbrains.kotlin.plugin.compose")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }''')
p.write_text(s)
# Upstream class namespace remains for reuse; identity-specific constants are changed.
for path,old,new in [('auth/PlanAuth.kt','const val AGENT_NAME = "OpenPhoneUse"','const val AGENT_NAME = "AgentSetu"'),
 ('security/SecretBox.kt','"phoneuse_secrets"','"agentsetu_secrets"')]:
 p=r/'app/src/main/java/com/phoneuse'/path;s=p.read_text();assert old in s;p.write_text(s.replace(old,new))
# Bound decoded HTTP bodies before SSE parsing or error decoding.
for name in ('OpenAiResponsesClient.kt', 'ChatCompletionsClient.kt'):
    p = r / 'app/src/main/java/com/phoneuse/model' / name
    s = p.read_text()
    old = 'val source = response.body?.source() ?: throw ModelException'
    assert s.count(old) == 1, name
    s = s.replace(old, 'val rawSource = response.body?.source() ?: throw ModelException')
    old = '                val parser = SseParser()'
    assert s.count(old) == 1, name
    s = s.replace(old, '                val source = modelStreamSource(rawSource)\n' +
                  '                val parser = SseParser(maxEventChars = 256 * 1024)')
    old = 'source.readUtf8Line()'
    assert s.count(old) == 1, name
    s = s.replace(old, 'source.readBoundedModelLine()')
    old = 'response.body?.string().orEmpty() } catch (e: IOException) { "" }'
    assert s.count(old) == 1, name
    s = s.replace(old, 'response.peekBody(16L * 1024).string() } catch (e: IOException) { "" }')
    p.write_text(s)

# Bound catalog bodies before loading IDs into memory.
p = r / 'app/src/main/java/com/phoneuse/model/SseParser.kt'
s = p.read_text()
old = 'class SseParser {'
assert s.count(old) == 1
s = s.replace(old, 'class SseParser(private val maxEventChars: Int = Int.MAX_VALUE) {')
old = "                if (hasData) data.append('\\n')\n                data.append(value)"
assert s.count(old) == 1
s = s.replace(old, '''                val separator = if (hasData) 1 else 0
                if (value.length > maxEventChars - data.length - separator) {
                    throw java.io.IOException("Model response exceeds the SSE event limit")
                }
''' + old)
p.write_text(s)

p = r / 'app/src/main/java/com/phoneuse/model/ChatCompletionsClient.kt'
s = p.read_text()
old = 'val body = response.body?.string().orEmpty()'
assert s.count(old) == 1
p.write_text(s.replace(old, 'val body = response.body?.source()?.let { modelStreamSource(it).readUtf8() }.orEmpty()'))
p = r / 'app/src/main/java/com/phoneuse/auth/PlanAuth.kt'
s = p.read_text()
old = 'parse(r.body?.string().orEmpty())'
assert s.count(old) == 1
p.write_text(s.replace(old, 'parse(r.body?.source()?.let { com.phoneuse.model.modelStreamSource(it).readUtf8() }.orEmpty())'))

# Strict API-key text-route allocation: keep upstream source pristine, apply an
# audited exact patch to the disposable build and never send a cap to SIWC.
p=r/'app/src/main/java/com/phoneuse/model/ModelTypes.kt';s=p.read_text()
old='    val verbosity: String? = null,\n)'
assert s.count(old)==1
p.write_text(s.replace(old,'    val verbosity: String? = null,\n    val strictTurnTokens: Int? = null,\n    val chatOutputCap: AgentSetuChatOutputCap? = null,\n    val allowCompatibilityRetry: Boolean = true,\n    val chatRequestReasoningEffort: Boolean = true,\n    val chatRequestStreamUsage: Boolean = true,\n)'))
p=r/'app/src/main/java/com/phoneuse/model/OpenAiResponsesClient.kt';s=p.read_text()
old='                val turn = send(body(instructions, input, tools, verbosity, carry, searchSources), onTextDelta, onSearch)'
assert s.count(old)==1
s=s.replace(old,'''                val wire = body(instructions, input, tools, verbosity, carry, searchSources)
                val bounded = options.strictTurnTokens?.let { AgentSetuTokenCap.limit(wire, auth, http, it) } ?: wire
                val turn = send(bounded, onTextDelta, onSearch)''')
old='                if (e.status != 400) throw e'
assert s.count(old)==1
p.write_text(s.replace(old,'                if (options.strictTurnTokens != null || e.status != 400) throw e'))
# Claude officially provides an estimated input count and hard max_tokens
# output parameter. Strict text mode sends exactly one capped generation.
p=r/'app/src/main/java/com/phoneuse/model/ClaudeClient.kt';s=p.read_text()
old='''        val messages = messages(input)
        var turn: ModelTurn? = null'''
assert s.count(old)==1
s=s.replace(old,'''        val messages = messages(input)
        options.strictTurnTokens?.let { allocation ->
            require(tools.isEmpty() && !options.webSearch && input.all { (it is InputItem.UserText && it.images.isEmpty()) || it is InputItem.AssistantText })
            val typed = messages.map { mapper.readValue(it.toString(), MessageParam::class.java) }
            val capped = try { AgentSetuClaudeCap.params(client, options.model, instructions, typed, allocation) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { throw toModelException(e) }
            val (part, paused) = stream(capped, onTextDelta, onSearch)
            require(!paused) { "Bounded Claude request cannot continue automatically" }
            return finish(part.turn, part.content)
        }
        var turn: ModelTurn? = null''')
old='                    ModelException(status, errorMessage(cause))'
assert s.count(old)==1
s=s.replace(old,'''                    val code = runCatching {
                        val body = json.parseToJsonElement(mapper.writeValueAsString(cause.body())).jsonObject
                        val error = body["error"] as? JsonObject
                        (error?.get("details") as? JsonObject)?.string("error_code")
                    }.getOrNull()
                    ModelException(status, errorMessage(cause), code = code)''')
p.write_text(s)
# Exact fixed-provider output ceilings; don't retry by dropping parameters.
p=r/'app/src/main/java/com/phoneuse/model/ChatCompletionsClient.kt';s=p.read_text()
old = '                if (e.status != 400) throw e'
assert s.count(old) == 1
s = s.replace(old, '                if (!options.allowCompatibilityRetry || e.status != 400 || e.afterOutput) throw e')
old='''        var effort = options.effort.takeIf { effortKey() !in noEffort }'''
assert s.count(old)==1
s=s.replace(old,'''        options.chatOutputCap?.let { cap ->
            require(tools.isEmpty() && !options.webSearch && input.all { (it is InputItem.UserText && it.images.isEmpty()) || it is InputItem.AssistantText })
            require(endpoint.baseUrl == cap.baseUrl)
            if (cap.requireSpendCap) AgentSetuOpenRouterSpend.requireAvailable(apiKey, http)
            return send(body(instructions, input, tools, null, true), onTextDelta)
        }
        var effort = options.effort.takeIf {
            options.chatRequestReasoningEffort && (!options.allowCompatibilityRetry || effortKey() !in noEffort)
        }''')
old='        var usage = endpoint.baseUrl !in noStreamOptions'
assert s.count(old)==1
s=s.replace(old, '        var usage = options.chatRequestStreamUsage && (!options.allowCompatibilityRetry || endpoint.baseUrl !in noStreamOptions)')
old='            put("model", options.model)'
assert s.count(old)==1
s=s.replace(old,'''            put("model", options.model)
            options.chatOutputCap?.let { cap ->
                put(cap.parameter, cap.tokens)
                if (cap.baseUrl == "https://openrouter.ai/api/v1/") {
                    put("provider", buildJsonObject {
                        put("require_parameters", true)
                        put("allow_fallbacks", false)
                    })
                }
            }''')
old='''                val inTok = u.int("prompt_tokens")
                val outTok = u.int("completion_tokens")
                val cached = (u["prompt_tokens_details"] as? JsonObject)?.int("cached_tokens") ?: 0
                if (inTok != null && outTok != null) usage = Usage(inTok, outTok, cached)'''
assert s.count(old)==1
s=s.replace(old,'''                if (u.isNotEmpty()) usage = AgentSetuChatOutputCap.reportedUsage(u)''')
p.write_text(s)
# Use local Android font families instead of the dormant upstream dynamic
# Google Fonts provider. Preserve the public theme API and all text styles.
p=r/'app/src/main/java/com/phoneuse/ui/theme/Theme.kt';s=p.read_text()
start=s.index('private val fontProvider = GoogleFont.Provider(')
end=s.index('/** Tabular figures',start)
s=s[:start]+'''/** Local Android family; no downloadable-font provider request. */
val PlexSans = FontFamily.SansSerif

/** Local Android monospace family for times, distances and counts. */
val PlexMono = FontFamily.Monospace

'''+s[end:]
for old in ('import androidx.compose.ui.text.googlefonts.Font\n',
            'import androidx.compose.ui.text.googlefonts.GoogleFont\n',
            'import androidx.compose.ui.text.font.FontWeight\n', 'import com.phoneuse.R\n'):
 assert s.count(old)==1
 s=s.replace(old,'')
p.write_text(s)
p=r/'app/src/main/res/values/font_certs.xml'
p.unlink()
assert not any('androidx.compose.ui.text.googlefonts' in f.read_text() or
               'com_google_android_gms_fonts_certs' in f.read_text()
               for f in (r/'app/src').rglob('*.kt'))
p=r/'app/build.gradle.kts';s=p.read_text()
old='    implementation(libs.compose.ui.text.google.fonts)\n'
assert s.count(old)==1
p.write_text(s.replace(old,''))
p=r/'gradle/libs.versions.toml';s=p.read_text()
old='compose-ui-text-google-fonts = { module = "androidx.compose.ui:ui-text-google-fonts" }\n'
assert s.count(old)==1
p.write_text(s.replace(old,''))
# Prune a discrete unused embedded map SDK from all generated AgentSetu variants.
# Keep exact historical vendored baseline intact; retain only text fallbacks.
p=r/'app/build.gradle.kts';s=p.read_text()
old='    implementation(libs.osmdroid)\n'
assert s.count(old)==1
s=s.replace(old,'')
# Place geofences are not part of a generated AgentSetu launcher and all
# variants deny precise/background location. Remove the proprietary SDK.
old='    // Place routines: geofences (Galaxy phones have Play services; without them place routines are off).\n    implementation(libs.play.services.location)\n'
assert s.count(old)==1
s=s.replace(old,'')
# Upgrade the Anthropic SDK's old transitive Jackson family together using the
# maintained LTS BOM. Keep audited AndroidX Core versions after font pruning
# drops the transitive version edge. Exact resolved versions are checked in release_checks.
old='    implementation(libs.anthropic.java)\n'
assert s.count(old)==1
s=s.replace(old,'    implementation(platform("com.fasterxml.jackson:jackson-bom:2.21.10"))\n'+
    '    constraints {\n'+
    '        implementation("io.opentelemetry:opentelemetry-api:1.67.0")\n'+
    '        implementation("io.opentelemetry:opentelemetry-common:1.67.0")\n'+
    '        implementation("io.opentelemetry:opentelemetry-context:1.67.0")\n'+
    '        implementation("androidx.core:core:1.19.0")\n'+
    '        implementation("androidx.core:core-ktx:1.19.0")\n'+
    '    }\n'+old)
p.write_text(s)
p=r/'gradle/libs.versions.toml';s=p.read_text()
for old in ('osmdroid = "6.1.20"\n', 'osmdroid = { module = "org.osmdroid:osmdroid-android", version.ref = "osmdroid" }\n',
            'playServicesLocation = "21.4.0"\n', 'play-services-location = { module = "com.google.android.gms:play-services-location", version.ref = "playServicesLocation" }\n'):
 assert s.count(old)==1
 s=s.replace(old,'')
p.write_text(s)
p=r/'app/proguard-rules.pro';s=p.read_text()
old='# Map tiles.\n-keep class org.osmdroid.** { *; }\n-dontwarn org.osmdroid.**\n'
assert s.count(old)==1
p.write_text(s.replace(old,'').replace('app\'s own classes and osmdroid stay whole','app\'s own classes stay whole'))
p=r/'app/src/main/java/com/phoneuse/PhoneUseApp.kt';s=p.read_text()
start=s.index('        // OSM tile policy:')
end=s.index('        AppGraph.init(this)',start)
s=s[:start]+s[end:]
for line in ('import org.osmdroid.config.Configuration\n','import java.io.File\n'):
 assert s.count(line)==1
 s=s.replace(line,'')
p.write_text(s)
p=r/'app/src/main/java/com/phoneuse/ui/routines/RoutineParts.kt';s=p.read_text()
start=s.index('/** Board RoutineBuilder\'s place map:')
end=s.index('/** The boards\' `.cap`:',start)
s=s[:start]+'''/** Embedded maps are not available in AgentSetu. */
@Composable
fun RadiusMap(lat: Double, lng: Double, radiusM: Int, modifier: Modifier = Modifier) {
    Text("Embedded map unavailable · radius ${radiusM} m", modifier)
}

'''+s[end:]
s='\n'.join(line for line in s.split('\n') if not line.startswith('import org.osmdroid.'))
for line in ('import android.graphics.Bitmap\n','import android.graphics.Canvas\n','import android.graphics.Paint\n','import android.graphics.drawable.BitmapDrawable\n','import androidx.compose.ui.viewinterop.AndroidView\n','import com.phoneuse.ui.cards.OsmAttribution\n','import kotlin.math.ln\n'):
 assert s.count(line)==1
 s=s.replace(line,'')
p.write_text(s)
assert not any('import org.osmdroid.' in f.read_text() for f in (r/'app/src/main/java').rglob('*.kt'))
# Preserve the dormant routine APIs and pure key logic, but never register
# location fences or accept broadcasts when location capability is absent.
p=r/'app/src/main/java/com/phoneuse/routine/RoutineScheduler.kt';s=p.read_text()
start=s.index('/**\n * Place routines as low-power geofences')
end=s.index('    companion object {',start)
s=s[:start]+'''/** AgentSetu variants do not expose place routines or geofence permissions. */
class RoutineGeofences(context: Context) {
    fun available(): Boolean = false
    fun clear() = Unit
    fun sync(routines: List<Routine>, onAdded: () -> Unit = {}, onUnavailable: () -> Unit = {}) {
        if (key(routines).isNotEmpty()) onUnavailable()
    }

'''+s[end:]
start=s.index('        const val ACTION_GEOFENCE')
end=s.index('    }\n}',start)
s=s[:start]+s[end:]
start=s.index('/** Geofence crossings from Play services. */')
end=s.index('/** The "잠금 해제 후 실행"',start)
s=s[:start]+s[end:]
s='\n'.join(line for line in s.split('\n') if not line.startswith('import com.google.android.gms.'))
for old in ('import android.Manifest\n','import android.annotation.SuppressLint\n','import android.content.pm.PackageManager\n'):
 assert s.count(old)==1
 s=s.replace(old,'')
p.write_text(s)
assert not any('import com.google.android.gms.' in f.read_text() for f in (r/'app/src/main/java').rglob('*.kt'))

# Home-screen widgets are not registered in any AgentSetu variant. Remove
# their UI, worker, lifecycle listener, resources and SDK, preserving the pure
# helper implementations and regression tests in the pinned source.
p=r/'app/build.gradle.kts';s=p.read_text()
old='    // Home-screen widgets (widget/): Glance, and WorkManager for the Today brief\'s background refresh.\n    implementation(libs.glance.appwidget)\n    implementation(libs.glance.material3)\n'
assert s.count(old)==1
p.write_text(s.replace(old, '    // WorkManager remains for the independent understanding worker.\n'))
p=r/'gradle/libs.versions.toml';s=p.read_text()
for old in ('glance = "1.2.0"\n',
            'glance-appwidget = { module = "androidx.glance:glance-appwidget", version.ref = "glance" }\n',
            'glance-material3 = { module = "androidx.glance:glance-material3", version.ref = "glance" }\n'):
 assert s.count(old)==1
 s=s.replace(old,'')
p.write_text(s)
widget=r/'app/src/main/java/com/phoneuse/widget'
for name in ('AskBarWidget','BriefWork','LiveTaskWidget','MemoryWidget','QuickActionsConfigActivity',
             'QuickAskActivity','RoutinesWidget','TodayBriefWidget','WidgetActions','WidgetSync'):
 (widget/(name+'.kt')).unlink()
p=widget/'WidgetUi.kt';s=p.read_text()
start=s.index('/** Widget wording that does not depend on Glance; pure so it is testable. */')
end=s.index('/** The glyph drawable of a tile icon. */',start)
p.write_text('package com.phoneuse.widget\n\nimport com.phoneuse.i18n.Lang\nimport com.phoneuse.i18n.tr\nimport java.time.Instant\nimport java.time.ZoneId\nimport java.time.ZonedDateTime\nimport java.time.format.TextStyle as FormatStyle\nimport java.util.Locale\n\n'+s[start:end])
p=widget/'QuickActionsWidget.kt';s=p.read_text()
grid=[line.strip() for line in s.splitlines() if line.strip().startswith('fun grid(')]
assert len(grid)==1
p.write_text('package com.phoneuse.widget\n\n/** Pure layout helper retained for the upstream regression suite; no widget is registered. */\nobject QuickActionsWidget {\n    '+grid[0]+'\n}\n')
p=widget/'WidgetLinks.kt';s=p.read_text()
start=s.index('    /** Pure check behind [promptOf]:')
end=s.index('    /** The app on the conversation',start)
pure=s[start:end].replace('Pure check behind [promptOf]', 'Retained pure signature check')
p.write_text('package com.phoneuse.widget\n\nimport android.content.Context\nimport android.content.Intent\nimport com.phoneuse.ui.LaunchToken\n\ndata class WidgetPrompt(val text: String, val typed: Boolean, val conversationId: Long? = null)\n\nobject WidgetLinks {\n    const val MAX_PROMPT = 1_000\n    // AgentSetu has no home-screen widget or widget prompt route.\n    fun promptOf(context: Context, intent: Intent?): WidgetPrompt? = null\n\n'+pure+'}\n')
p=r/'app/src/main/java/com/phoneuse/app/AppGraph.kt';s=p.read_text()
old='        // Home-screen widgets follow the runner, routines, tiles and memories from here.\n        com.phoneuse.widget.WidgetSync.start(app)\n'
assert s.count(old)==1
p.write_text(s.replace(old,''))
for name in ('actions','ask','brief','live','memory','routines'):
 (r/'app/src/main/res/xml'/('widget_'+name+'_info.xml')).unlink()
p=r/'app/src/main/AndroidManifest.xml';s=p.read_text()
lines=[line for line in s.splitlines(keepends=True) if 'android:name="androidx.glance.' in line or 'android:name="androidx.core.widget.RemoteViewsCompatService"' in line]
assert len(lines)==7 and all('tools:node="remove"' in line for line in lines)
for line in lines:
 s=s.replace(line,'')
p.write_text(s)
assert not any('import androidx.glance.' in f.read_text() for f in (r/'app/src/main/java').rglob('*.kt'))

# The offline preview does not have notification permission or a notification UI.
# Disable dormant upstream posting paths rather than regranting POST_NOTIFICATIONS.
# Assert exact pinned source snippets so an upstream update cannot silently evade the patch.
p=r/'app/src/main/java/com/phoneuse/notify/Notifier.kt';s=p.read_text()
old='''    fun canPost(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED'''
assert s.count(old)==1
s=s.replace(old, '    fun canPost(context: Context): Boolean = false // AgentSetu offline preview')
old='''        if (!canPost(context)) return false
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        return try {
            nm.notify(tag, id, notification)
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "notification refused")
            false
        }'''
assert s.count(old)==1
s=s.replace(old, '        return false // AgentSetu offline preview: do not post notifications.')
old='''        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        try {
            val sbn = nm.activeNotifications.firstOrNull { it.id == id && it.tag == tag } ?: return
            val updated = Notification.Builder.recoverBuilder(context, sbn.notification)
                .setSubText(tr("Reply queued: sends when the current task ends", "답장 대기 중: 지금 작업이 끝나면 보내요"))
                .setOnlyAlertOnce(true)
                .build()
            nm.notify(tag, id, updated)
        } catch (e: Exception) {
            Log.w(TAG, "marking the reply queued failed: ${e.javaClass.simpleName}")
        }'''
assert s.count(old)==1
s=s.replace(old, '        return // AgentSetu offline preview: no notification is queued.')
for imp in ('import android.Manifest\n','import android.content.pm.PackageManager\n','import android.util.Log\n'):
    s=s.replace(imp,'')
assert 'nm.notify(' not in s
p.write_text(s)
# Adjust only identity assertion literals, preserving the upstream regression suite.
p=r/'app/src/test/java/com/phoneuse/auth/PlanAuthTest.kt';s=p.read_text()
assert s.count('assertEquals("OpenPhoneUse",') == 2
p.write_text(s.replace('assertEquals("OpenPhoneUse",','assertEquals("AgentSetu",'))
# Keep resource names needed by dormant upstream source, replace upstream launcher art.
res=r/'app/src/main/res'
for p in res.glob('drawable*-nodpi/ic_launcher_*.png'):p.unlink()
for name in ('ic_launcher_background','ic_launcher_flat','ic_launcher_monochrome','ic_stat_phoneuse'):
 (res/'drawable'/f'{name}.xml').write_text((res/'drawable/agentsetu_icon.xml').read_text())
PY
# Preserve upstream LICENSE file untouched. Add AgentSetu's own and attribution.
cp "$root/LICENSE" "$baseline/AGENTSETU-LICENSE"
# The generated launcher exposes these original notices offline. Resource
# references keep the raw texts in minified release artifacts.
mkdir -p "$baseline/app/src/main/res/raw"
cp "$baseline/LICENSE" "$baseline/app/src/main/res/raw/agentsetu_upstream_license.txt"
cp "$root/LICENSE" "$baseline/app/src/main/res/raw/agentsetu_own_license.txt"
cp "$root/THIRD_PARTY_NOTICES" "$baseline/app/src/main/res/raw/agentsetu_third_party_notices.txt"
