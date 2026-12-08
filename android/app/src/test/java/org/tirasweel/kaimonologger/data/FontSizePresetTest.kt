package org.tirasweel.kaimonologger.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FontSizePresetTest {
    @Test
    fun fromKeyResolvesPresetsAndFallsBackToCompact() {
        assertEquals(FontSizePreset.Small, FontSizePreset.fromKey("small"))
        assertEquals(FontSizePreset.Compact, FontSizePreset.fromKey("compact"))
        assertEquals(FontSizePreset.Standard, FontSizePreset.fromKey("standard"))
        assertEquals(FontSizePreset.Large, FontSizePreset.fromKey("large"))
        assertEquals(FontSizePreset.Compact, FontSizePreset.fromKey(null))
        assertEquals(FontSizePreset.Compact, FontSizePreset.fromKey("unknown"))
    }

    @Test
    fun scalesAreStrictlyIncreasing() {
        val scales = FontSizePreset.entries.map { it.scale }
        assertTrue(scales.zipWithNext().all { (a, b) -> a < b })
    }
}
