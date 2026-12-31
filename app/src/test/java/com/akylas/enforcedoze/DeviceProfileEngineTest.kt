package com.akylas.enforcedoze

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceProfileEngineTest {

    @Test
    fun pixelAndroid18_autoSelectsFingerprintSafeProfile() {
        val hw = DeviceHardwareSnapshot(
            manufacturer = "Google",
            brand = "google",
            model = "Pixel 9 Pro",
            device = "caiman",
            sdkInt = 38,
            hasFingerprintHardware = true,
        )

        val rec = DeviceProfileEngine.computeRecommendation(hw)

        assertEquals(DeviceFamily.GOOGLE_PIXEL, rec.family)
        assertTrue(rec.useQuickDoze)
        assertFalse(rec.disableMotionSensors)
        assertEquals(30, rec.dozeEnterDelaySeconds)
        assertFalse(rec.turnOffAllSensorsInDoze)
        assertFalse(rec.turnOffBiometricsInDoze)
        assertFalse(rec.turnOnBatterySaverInDoze)
        assertFalse(rec.waitForUnlock)
        assertNotNull(rec.fingerprintSafetyNote)
        assertTrue(rec.autoSelectedPermissions.contains("DUMP"))
        assertTrue(rec.autoSelectedPermissions.contains("WRITE_SECURE_SETTINGS"))
        assertTrue(rec.autoSelectedPermissions.contains("READ_PHONE_STATE"))
        assertTrue(rec.autoSelectedPermissions.contains("BATTERY_WHITELIST"))
        assertTrue(rec.autoSelectedPermissions.contains("POST_NOTIFICATIONS"))
    }

    @Test
    fun pixelAndroid14_disablesMotionRestrictionAndUses30sSettleDelay() {
        val hw = DeviceHardwareSnapshot(
            manufacturer = "Google",
            brand = "google",
            model = "Pixel 7",
            device = "panther",
            sdkInt = 34,
            hasFingerprintHardware = true,
        )

        val rec = DeviceProfileEngine.computeRecommendation(hw)

        assertEquals(DeviceFamily.GOOGLE_PIXEL, rec.family)
        assertFalse(rec.useQuickDoze)
        assertFalse(rec.disableMotionSensors)
        assertEquals(30, rec.dozeEnterDelaySeconds)
    }

    @Test
    fun samsungWithFingerprintAndroid16_enablesQuickDozeAnd15sDelay() {
        val hw = DeviceHardwareSnapshot(
            manufacturer = "samsung",
            brand = "samsung",
            model = "SM-S938B",
            device = "pa3q",
            sdkInt = 36,
            hasFingerprintHardware = true,
        )

        val rec = DeviceProfileEngine.computeRecommendation(hw)

        assertEquals(DeviceFamily.SAMSUNG, rec.family)
        assertTrue(rec.useQuickDoze)
        assertFalse(rec.disableMotionSensors)
        assertEquals(15, rec.dozeEnterDelaySeconds)
        assertNotNull(rec.fingerprintSafetyNote)
    }

    @Test
    fun genericDeviceWithoutFingerprintAndroid14_usesImmediateDoze() {
        val hw = DeviceHardwareSnapshot(
            manufacturer = "Generic",
            brand = "generic",
            model = "Tablet",
            device = "tab",
            sdkInt = 34,
            hasFingerprintHardware = false,
        )

        val rec = DeviceProfileEngine.computeRecommendation(hw)

        assertEquals(DeviceFamily.GENERIC, rec.family)
        assertFalse(rec.useQuickDoze)
        assertTrue(rec.disableMotionSensors)
        assertEquals(0, rec.dozeEnterDelaySeconds)
        assertNull(rec.fingerprintSafetyNote)
    }
}
