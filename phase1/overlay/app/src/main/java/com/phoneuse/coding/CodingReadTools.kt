package com.phoneuse.coding

import com.phoneuse.model.InputItem
import com.phoneuse.model.ToolSpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Scoped read-only tool registry using upstream ToolSpec; does not initialize phone ToolRegistry/ToolExecutor. */
internal object CodingReadTools {
    private val names = setOf("coding_status", "coding_checkpoint_count")
    private val schema = buildJsonObject {
        put("type", "object")
        put("additionalProperties", false)
        put("properties", JsonObject(emptyMap()))
    }
    val specs: List<ToolSpec> = names.sorted().map { ToolSpec(it, "Read bounded local coding workflow metadata", schema) }

    fun execute(s: WorkflowSnapshot, expectedRunId: String, expectedVersion: Long,
                call: InputItem.FunctionCall): JsonObject {
        s.validate()
        require(s.runId == expectedRunId && s.version == expectedVersion)
        require(call.name in names && call.argumentsJson.length <= 128)
        // No parameters, no arbitrary file path, phone action, shell or network.
        require(Json.parseToJsonElement(call.argumentsJson) == JsonObject(emptyMap()))
        return when (call.name) {
            "coding_status" -> buildJsonObject { put("phase", s.phase.name); put("task", s.task); put("attempt", s.attempt) }
            "coding_checkpoint_count" -> buildJsonObject { put("acceptedSynthetic", s.accepted); put("mockOnly", true) }
            else -> error("Tool refused")
        }
    }
}
