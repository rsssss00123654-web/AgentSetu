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
