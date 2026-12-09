package com.example.tvapp.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class RegionLabelsTest {

    @Test
    fun positiveOffset() {
        assertEquals("МСК+2", RegionLabels.moscowOffsetSuffix(listOf(5, 5, 6)))
    }

    @Test
    fun negativeOffset() {
        assertEquals("МСК-2", RegionLabels.moscowOffsetSuffix(listOf(1)))
    }

    @Test
    fun moscowItselfHasNoSuffix() {
        assertEquals(null, RegionLabels.moscowOffsetSuffix(listOf(3)))
    }

    @Test
    fun unknownOffsetsHaveNoSuffix() {
        assertEquals(null, RegionLabels.moscowOffsetSuffix(emptyList()))
    }
}
