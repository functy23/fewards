package com.functy.fewards.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeEngineTest {
    @Test fun missingOrUnknownEngineKeepsMiuix() {
        assertEquals(ThemeEngine.MIUIX, ThemeEngine.fromName(null))
        assertEquals(ThemeEngine.MIUIX, ThemeEngine.fromName("unknown"))
    }

    @Test fun storedEngineNamesSurviveReload() {
        assertEquals(ThemeEngine.COUI, ThemeEngine.fromName("COUI"))
        for (engine in ThemeEngine.entries) {
            assertEquals(engine, ThemeEngine.fromName(engine.name))
        }
    }
}
