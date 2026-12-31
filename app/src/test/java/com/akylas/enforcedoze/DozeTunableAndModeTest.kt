package com.akylas.enforcedoze

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DozeTunableAndModeTest {

    @Test
    fun deviceConfigCommandsIncludeDeviceIdleNamespace() {
        val tunableString = "light_after_inactive_to=300000,idle_to=3600000"
        val commands = DozeTunableHandler.buildDeviceConfigCommands(tunableString)

        assertEquals(2, commands.size)
        assertEquals("device_config put device_idle light_after_inactive_to 300000", commands[0])
        assertEquals("device_config put device_idle idle_to 3600000", commands[1])
    }

    @Test
    fun tunablesCatalogCoversAll26KeysWithHumanFormatting() {
        assertEquals(26, DozeTunablesCatalog.all.size)
        val first = DozeTunablesCatalog.all.first { it.key == DozeTunableConstants.KEY_LIGHT_IDLE_AFTER_INACTIVE_TIMEOUT }
        assertEquals("5 min (300000 ms)", first.formatHumanValue("300000"))
        assertTrue(DozeTunablesCatalog.all.all { it.humanTitle.isNotBlank() && it.humanDescription.isNotBlank() })
    }

    @Test
    fun legacyShizukuExecutionModeMigratesDirectlyToPorter() {
        assertEquals(ExecutionMode.PORTER, ExecutionMode.fromPref("shizuku"))
        assertEquals(ExecutionMode.PORTER, ExecutionMode.fromPref("porter"))
        assertEquals(ExecutionMode.PORTER, ExecutionMode.fromPref(null))
        assertEquals(ExecutionMode.ROOT, ExecutionMode.fromPref("root"))
        assertEquals(ExecutionMode.ADB_ONLY, ExecutionMode.fromPref("adb"))
    }
}
