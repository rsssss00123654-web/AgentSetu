package com.phoneuse.coding

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

@Serializable
internal data class HostScope(val repository: String, val branch: String, val model: String, val allowPush: Boolean) {
    fun validate() {
        require(repository.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) && repository.length <= 200)
        require(branch.matches(Regex("(feat|fix|chore|docs|test)/[A-Za-z0-9][A-Za-z0-9._/-]{0,100}")) && ".." !in branch)
        require(model.matches(Regex("[A-Za-z0-9_.:-]{1,100}")))
    }
}
@Serializable
internal data class HostCheckpoint(val task: Int, val fingerprint: String, val digest: String, val attempt: Int)

@Serializable
internal data class HostJob(val id: String, val repository: String, val branch: String, val base: String,
    val goalHash: String, val state: String, val attempt: Int, val reason: String, val paths: List<String>,
    val digest: String, val testExit: Int?, val codexExit: Int?, val commit: String,
    val automatic: Boolean = false, val loopPhase: String = "", val taskNumber: Int = 0,
    val modelCalls: Int = 0, val maxTasks: Int = 0, val checkpoints: List<HostCheckpoint> = emptyList(),
    val pauseRequested: Boolean = false, val paused: Boolean = false, val relayId: String = "",
    val plannerMode: String = "HOST", val tokenBudget: Long = 500000, val inputTokens: Long = 0,
    val outputTokens: Long = 0, val usageUnknown: Boolean = false,
    val estimatedBudgetMicros: Long = 0, val estimatedMicros: Long = 0) {
    fun validate(scope: HostScope) {
        require(repository == scope.repository && branch == scope.branch && id.matches(Regex("[a-f0-9-]{36}")))
        require(base.matches(Regex("[a-f0-9]{40,64}")) && goalHash.matches(Regex("[a-f0-9]{64}")))
        require(state in setOf("RUNNING","STOP_REQUESTED","READY_FOR_REVIEW","FAILED","STOPPED","UNKNOWN","PUBLISHING","PUSHED"))
        require(attempt in 1..2 && reason.length <= 240 && paths.size <= 100 &&
            paths.distinct().size == paths.size && paths.all { it.length in 1..240 && it.none(Char::isISOControl) })
        require(digest.isEmpty() || digest.matches(Regex("[a-f0-9]{64}")))
        require(commit.isEmpty() || commit.matches(Regex("[a-f0-9]{40,64}")))
        if (state in setOf("READY_FOR_REVIEW","PUSHED","PUBLISHING")) require(paths.isNotEmpty() && digest.isNotEmpty() && testExit == 0 && codexExit == 0)
        if (state == "PUSHED") require(commit.isNotEmpty())
        if (automatic) {
            require(maxTasks in 1..3 && modelCalls in 0..17 && taskNumber in 0..(maxTasks + 1))
            require(plannerMode in setOf("HOST","PROJECT_RELAY") && tokenBudget in 1L..10000000L)
            require(inputTokens in 0L..1700000000L && outputTokens in 0L..1700000000L)
            require(estimatedBudgetMicros in 0L..1000000000L && estimatedMicros >= 0)
            require(relayId.isEmpty() || (plannerMode == "PROJECT_RELAY" && relayId.matches(Regex("[a-f0-9-]{36}"))))
            if (state in setOf("READY_FOR_REVIEW","PUBLISHING","PUSHED"))
                require(!paused && !pauseRequested && relayId.isEmpty() && !usageUnknown &&
                    inputTokens + outputTokens <= tokenBudget &&
                    (estimatedBudgetMicros == 0L || estimatedMicros <= estimatedBudgetMicros))
            require(loopPhase in setOf("PRECHECK", "PLANNER", "DEVELOPER", "TESTING", "REVIEWER",
                "CHECKPOINT", "FINAL_REVIEW", "COMPLETE", "STOPPED", "BLOCKED"))
            require(checkpoints.size <= maxTasks && checkpoints.map { it.task } == (1..checkpoints.size).toList())
            require(checkpoints.all { it.fingerprint.matches(Regex("[a-f0-9]{64}")) &&
                it.digest.matches(Regex("[a-f0-9]{64}")) && it.attempt in 1..2 })
            if (state in setOf("READY_FOR_REVIEW", "PUBLISHING", "PUSHED"))
                require(loopPhase == "COMPLETE" && checkpoints.isNotEmpty() && checkpoints.last().digest == digest)
        }
    }
}
@Serializable
internal data class HostStatus(val scope: HostScope, val job: HostJob?) {
    fun validate(): HostStatus { scope.validate(); job?.validate(scope); return this }
}

@Serializable
internal data class HostRelay(val id: String, val relayId: String, val prompt: String)

@Serializable
internal data class HostReview(val id: String, val digest: String, val patch: String, val truncated: Boolean)

/** HTTPS with platform trust, no redirects, no auth retry and bounded response. Session bearer never persisted. */
internal class HostClient(base: String, private val token: String) {
    private val url = requireNotNull(base.toHttpUrlOrNull()).also {
        require(it.isHttps && it.username.isEmpty() && it.password.isEmpty() && it.encodedPath == "/" && it.query == null && it.fragment == null)
    }
    init { require(token.matches(Regex("[A-Za-z0-9_-]{43,128}"))) }
    private val http = secureProviderHttp().newBuilder()
        .callTimeout(35, TimeUnit.SECONDS).build()
    private val json = Json { ignoreUnknownKeys = false }
    fun request(action: String, payload: JsonObject? = null): HostStatus {
        require(action in setOf("status","task","correct","stop","publish","auto","pause","resume","relay-reply"))
        return json.decodeFromString(HostStatus.serializer(), execute(action,payload)).validate()
    }
    fun relay(job: HostJob): HostRelay {
        require(job.relayId.isNotEmpty())
        val payload = kotlinx.serialization.json.buildJsonObject {
            put("id", kotlinx.serialization.json.JsonPrimitive(job.id))
            put("relayId", kotlinx.serialization.json.JsonPrimitive(job.relayId))
        }
        return json.decodeFromString(HostRelay.serializer(),execute("relay",payload)).also {
            require(it.id == job.id && it.relayId == job.relayId && it.prompt.length in 1..36000)
        }
    }
    fun review(job: HostJob): HostReview {
        val payload = kotlinx.serialization.json.buildJsonObject {
            put("id", kotlinx.serialization.json.JsonPrimitive(job.id))
            put("digest", kotlinx.serialization.json.JsonPrimitive(job.digest))
        }
        return json.decodeFromString(HostReview.serializer(),execute("review",payload)).also {
            require(it.id == job.id && it.digest == job.digest && it.patch.length <= 48_000)
        }
    }
    private fun execute(action: String, payload: JsonObject?): String {
        require((action == "status") == (payload == null))
        val request = Request.Builder().url(url.newBuilder().addPathSegments("v1/$action").build())
            .header("Authorization", "Bearer $token")
            .header("Accept","application/json")
        if (payload != null) request.post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
        http.newCall(request.build()).execute().use { response ->
            check(response.isSuccessful) { "Host refused request" }
            val source = checkNotNull(response.body).source()
            check(!source.request(262_145)) { "Host response too large" }
            return source.readUtf8()
        }
    }
}


