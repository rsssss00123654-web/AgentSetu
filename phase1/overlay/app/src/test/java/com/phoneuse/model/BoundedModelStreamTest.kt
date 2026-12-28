package com.phoneuse.model

import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class BoundedModelStreamTest {
    @Test fun exactLimitCanEndNormally() {
        val source = modelStreamSource(Buffer().writeUtf8("a\nb\n"), limit = 4)
        assertEquals("a", source.readUtf8Line())
        assertEquals("b", source.readUtf8Line())
        assertEquals(null, source.readUtf8Line())
    }

    @Test fun totalBudgetAppliesAcrossLinesAndToUnterminatedInput() {
        val source = modelStreamSource(Buffer().writeUtf8("a\nb\nc"), limit = 4)
        assertEquals("a", source.readUtf8Line())
        assertEquals("b", source.readUtf8Line())
        assertThrows(IOException::class.java) { source.readUtf8Line() }
        val unterminated = modelStreamSource(Buffer().writeUtf8("abcde"), limit = 4)
        assertThrows(IOException::class.java) { unterminated.readUtf8Line() }
    }
}
