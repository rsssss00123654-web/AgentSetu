package com.phoneuse.coding

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID

@Serializable
internal data class ActionsReceipt(val repository: String, val workflow: Long, val branch: String,
    val requestId: String = UUID.randomUUID().toString(), val runId: Long? = null, val expectedSha: String? = null) {
    fun validate(): ActionsReceipt {
        require(repository.length <= 150 && repository.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) &&
            repository.split('/').none { it in setOf(".", "..") })
        require(workflow > 0 && (runId == null || runId > 0))
        require(branch.matches(Regex("(feat|fix|chore|docs|test)/[A-Za-z0-9][A-Za-z0-9._/-]{0,100}")) &&
            ".." !in branch && !branch.endsWith("/") && !branch.endsWith(".lock"))
        require(expectedSha == null || expectedSha.matches(Regex("[0-9a-f]{40}")))
        require(UUID.fromString(requestId).toString() == requestId)
        return this
    }
    val title get() = "AgentSetu $requestId"
}

internal data class ActionsStatus(val id: Long, val status: String, val conclusion: String?, val sha: String, val runAttempt: Int? = null) {
    val completed get() = status == "completed"
}

/** Only receipt metadata, never token or goal. Pending intent survives app restart. */
internal class ActionsReceiptStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("agentsetu_actions_receipt", Context.MODE_PRIVATE)
    fun load(): ActionsReceipt? = prefs.getString("receipt", null)?.let {
        require(it.length <= 1024)
        Json.decodeFromString(ActionsReceipt.serializer(), it).validate()
    }
    fun save(r: ActionsReceipt) {
        r.validate()
        check(prefs.edit().putString("receipt", Json.encodeToString(ActionsReceipt.serializer(), r)).commit())
    }
    fun clear() { check(prefs.edit().remove("receipt").commit()) }
}

/** Fixed GitHub API origin and scoped numeric workflow/run IDs. No retry, redirect or remote-provided URLs. */
internal class GitHubExecution(private val token: String) {
    private val http = secureProviderHttp()
    init { require(token.length in 16..512 && token.none { it.isWhitespace() || it.isISOControl() }) }

    fun dispatch(receipt: ActionsReceipt, goal: String): Long {
        receipt.validate(); require(receipt.runId == null)
        require(goal.length in 1..1500 && goal.none { it == '\u0000' })
        val reviewedCommit = requireNotNull(receipt.expectedSha) { "A reviewed commit is required" }
        val body = buildJsonObject {
            put("ref",receipt.branch)
            put("return_run_details",true)
            putJsonObject("inputs") { put("agentsetu_request_id",receipt.requestId); put("expected_sha",reviewedCommit); put("goal",goal) }
        }
        val (code, raw) = request(receipt,"workflows/${receipt.workflow}/dispatches",body)
        // 204 or any unexpected response is ambiguous: do not retry.
        check(code == 200)
        return Json.parseToJsonElement(raw).jsonObject.getValue("workflow_run_id").jsonPrimitive.long.also { require(it > 0) }
    }

    fun status(receipt: ActionsReceipt, candidateId: Long = checkNotNull(receipt.runId)): ActionsStatus {
        receipt.validate(); require(candidateId > 0 && (receipt.runId == null || receipt.runId == candidateId))
        val (code, raw) = request(receipt,"runs/$candidateId")
        check(code == 200)
        return parseStatus(receipt,candidateId,raw)
    }

    /** Reconcile a lost dispatch response using reads only. */
    fun findRun(receipt: ActionsReceipt): ActionsStatus? {
        receipt.validate()
        require(receipt.runId == null)
        val sha = requireNotNull(receipt.expectedSha)
        val (code, raw) = request(receipt, "workflows/${receipt.workflow}/runs", query = mapOf(
            "branch" to receipt.branch, "head_sha" to sha, "event" to "workflow_dispatch", "per_page" to SEARCH_LIMIT.toString(),
        ))
        check(code == 200)
        val match = matchRunList(receipt, raw) ?: return null
        return status(receipt, match.id)
    }

    fun cancel(receipt: ActionsReceipt) {
        val current = status(receipt)
        check(!current.completed)
        val (code, _) = request(receipt,"runs/${current.id}/cancel",buildJsonObject {})
        check(code == 202)
    }

    fun candidateEvidence(receipt: ActionsReceipt): FinalCandidateReceipt {
        require(receipt.expectedSha != null)
        val verified = status(receipt)
        require(verified.completed && verified.conclusion == "success")
        val runAttempt = requireNotNull(verified.runAttempt)
        val (code, raw) = request(receipt, "runs/${verified.id}/artifacts", query = mapOf("per_page" to "20"))
        check(code == 200)
        val root = Json.parseToJsonElement(raw).jsonObject
        val artifacts = root.getValue("artifacts").jsonArray.map { it.jsonObject }
        require(root.getValue("total_count").jsonPrimitive.int == artifacts.size && artifacts.size <= 20)
        val final = artifacts.single { it["name"]?.jsonPrimitive?.content == "verified-candidate-run-$runAttempt" }
        val data = downloadEvidence(receipt, final, verified, 16 * 1024)
        val receiptJson = readCandidateArchive(data, mapOf("agentsetu-final-receipt.json" to 4096))
        val proof = Json.decodeFromString<FinalCandidateReceipt>(receiptJson.values.single().decodeToString())
        proof.validate(receipt, verified)
        val candidate = artifacts.single { it["id"]?.jsonPrimitive?.longOrNull == proof.candidate_artifact_id }
        verifyCandidatePatch(proof, downloadEvidence(receipt, candidate, verified, 256 * 1024))
        return proof
    }

    private fun downloadEvidence(r: ActionsReceipt, artifact: JsonObject, run: ActionsStatus, limit: Int): ByteArray {
        val id = artifact.getValue("id").jsonPrimitive.long
        val workflow = artifact.getValue("workflow_run").jsonObject
        require(id > 0 && artifact.getValue("expired").jsonPrimitive.booleanOrNull == false &&
            workflow.getValue("id").jsonPrimitive.long == run.id && workflow.getValue("head_sha").jsonPrimitive.content == run.sha &&
            artifact.getValue("size_in_bytes").jsonPrimitive.long in 1..limit.toLong())
        val digest = artifact.getValue("digest").jsonPrimitive.content
        require(digest.matches(Regex("sha256:[0-9a-f]{64}")))
        val url = githubUrl(r, "artifacts/$id/zip")
        val location = http.newCall(githubRequest(url).build()).execute().use { response ->
            require(response.code == 302)
            requireNotNull(response.header("Location")).toHttpUrl()
        }
        require(location.isHttps && location.port == 443 && location.username.isEmpty() && location.password.isEmpty() &&
            (location.host.endsWith(".blob.core.windows.net") || location.host.endsWith(".actions.githubusercontent.com")))
        val bytes = http.newCall(Request.Builder().url(location).build()).execute().use { response ->
            require(response.isSuccessful)
            val content = response.body.source()
            require(!content.request(limit + 1L))
            content.readByteArray()
        }
        require("sha256:" + HostProofProtocol.sha256(bytes) == digest)
        return bytes
    }

    private fun request(r: ActionsReceipt, path: String, body: JsonObject? = null,
        query: Map<String, String> = emptyMap()): Pair<Int,String> {
        val url = githubUrl(r, path).newBuilder().apply {
                query.forEach { (name, value) -> addQueryParameter(name, value) }
            }.build()
        val builder = githubRequest(url)
        if (body != null) builder.post(body.toString().toRequestBody("application/json".toMediaType()))
        return http.newCall(builder.build()).execute().use { response ->
            val source = response.body?.source()
            check(source == null || !source.request(262_145))
            response.code to (source?.readUtf8() ?: "")
        }
    }

    private fun githubUrl(r: ActionsReceipt, path: String) = "https://api.github.com/".toHttpUrl().newBuilder()
        .addPathSegments("repos/${r.repository}/actions/$path").build()

    private fun githubRequest(url: okhttp3.HttpUrl) = Request.Builder().url(url)
        .header("Authorization","Bearer $token").header("Accept","application/vnd.github+json")
        .header("X-GitHub-Api-Version","2026-03-10")

    companion object {
        private const val SEARCH_LIMIT = 20

        fun matchRunList(receipt: ActionsReceipt, raw: String): ActionsStatus? {
            require(receipt.runId == null && receipt.expectedSha != null)
            val result = Json.parseToJsonElement(raw).jsonObject
            val count = result.getValue("total_count").jsonPrimitive.also { require(!it.isString) }.int
            val runs = result.getValue("workflow_runs").jsonArray
            require(count in 0..SEARCH_LIMIT && count == runs.size) { "Incomplete run list; inspect the exact run ID" }
            val match = runs.map { it.jsonObject }.filter { it["display_title"]?.jsonPrimitive?.content == receipt.title }
            require(match.size <= 1) { "Ambiguous run correlation" }
            return match.singleOrNull()?.let { parseStatus(receipt, it.getValue("id").jsonPrimitive.long, it.toString()) }
        }

        fun parseStatus(r: ActionsReceipt, id: Long, raw: String): ActionsStatus {
            r.validate(); require(id > 0 && (r.runId == null || r.runId == id))
            val o = Json.parseToJsonElement(raw).jsonObject
            fun str(key: String) = o.getValue(key).jsonPrimitive.also { require(it.isString) }.content
            fun num(key: String) = o.getValue(key).jsonPrimitive.also { require(!it.isString) }.long
            require(num("id") == id && num("workflow_id") == r.workflow)
            require(str("head_branch") == r.branch && str("event") == "workflow_dispatch" && str("display_title") == r.title)
            require(o.getValue("repository").jsonObject.getValue("full_name").jsonPrimitive.content.equals(r.repository,ignoreCase=true))
            val sha = str("head_sha").also { require(it.matches(Regex("[0-9a-f]{40}"))) }
            require(r.expectedSha == null || sha == r.expectedSha) { "Run does not match the reviewed commit" }
            val state = str("status").also { require(it in setOf("queued","in_progress","completed","waiting","requested","pending")) }
            val conclusion = o["conclusion"]?.jsonPrimitive?.contentOrNull
            require((state == "completed") == (conclusion != null))
            require(conclusion == null || conclusion in setOf("success","failure","cancelled","skipped","neutral","timed_out","action_required","stale","startup_failure"))
            val runAttempt = o["run_attempt"]?.jsonPrimitive?.let { require(!it.isString); it.int.also { count -> require(count > 0) } }
            return ActionsStatus(id,state,conclusion,sha,runAttempt)
        }
    }
}
