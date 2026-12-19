package com.phoneuse.coding

/** Bounded, transient progress for streaming typed model responses. Never executes or logs a delta. */
internal class ModelStreamPreview(private val publish: (Int) -> Unit, private val textPreview: (String) -> Unit = {}) {
    private val buffer = StringBuilder()
    private var count = 0
    private var closed = false
    @Synchronized fun delta(text: String) {
        if (closed) return
        // Existing adapter accepts a final response of at most 8000 chars. Clamp the preview.
        val next = (count.toLong() + text.length.toLong()).coerceAtMost(8000L).toInt()
        if (next == count) return
        val delta = text.take(next - count).filter { !it.isISOControl() || it == '\n' || it == '\t' }
        buffer.append(delta)
        count = next
        // Consumer exceptions must not escape the provider's IO callback.
        runCatching { publish(count) }
        runCatching { textPreview(buffer.toString()) }
    }
    @Synchronized fun close() { closed = true; buffer.clear() }
}
