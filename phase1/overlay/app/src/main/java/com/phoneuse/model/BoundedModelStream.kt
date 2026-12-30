package com.phoneuse.model

import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.buffer
import java.io.IOException

/** Limits decoded bytes, including event framing and unsolicited reasoning. */
internal fun modelStreamSource(
    source: BufferedSource,
    limit: Long = 2L * 1024 * 1024,
): BufferedSource {
    require(limit > 0)
    return object : ForwardingSource(source) {
        private var remaining = limit

        override fun read(sink: Buffer, byteCount: Long): Long {
            if (byteCount == 0L) return 0
            if (remaining == 0L) {
                if (source.exhausted()) return -1
                throw IOException("Model response exceeds the decoded stream limit")
            }
            val consumed = super.read(sink, minOf(byteCount, remaining))
            if (consumed > 0) remaining -= consumed
            return consumed
        }
    }.buffer()
}

/** Bound a single SSE line before decoding it or handing it to the event parser. */
internal fun BufferedSource.readBoundedModelLine(limit: Long = 128L * 1024): String? {
    require(limit in 1 until Long.MAX_VALUE)
    if (indexOf('\n'.code.toByte(), 0, limit + 1) < 0 && request(limit + 1)) {
        throw IOException("Model response exceeds the SSE line limit")
    }
    return readUtf8Line()
}
