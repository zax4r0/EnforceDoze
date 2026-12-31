package com.akylas.enforcedoze

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileHelperTest {

    @Test
    fun parsesPixelPersonalPrivateSpaceAndRestrictedWorkProfile() {
        val dumpsys = """
            Users:
              UserInfo{0:Vishwas:4c13} serialNo=0 isPrimary=true
                Type: android.os.usertype.full.SYSTEM
                State: RUNNING_UNLOCKED
                Effective restrictions:
                  none
              UserInfo{10:Private space:1010} serialNo=15 isPrimary=false parentId=0
                Type: android.os.usertype.profile.PRIVATE
                Flags: 4112 (INITIALIZED|PROFILE)
                State: RUNNING_UNLOCKED
                Effective restrictions:
                  no_install_unknown_sources
              UserInfo{11:Work profile:1030} serialNo=16 isPrimary=false parentId=0
                Type: android.os.usertype.profile.MANAGED
                Flags: 4144 (INITIALIZED|MANAGED_PROFILE|PROFILE)
                State: RUNNING_UNLOCKED
                Effective restrictions:
                  no_debugging_features
        """.trimIndent()

        val profiles = ProfileHelper.parseProfilesFromDumpsysUser(dumpsys)
        assertEquals(3, profiles.size)

        val personal = profiles.first { it.userId == 0 }
        assertEquals(ProfileKind.PERSONAL, personal.kind)
        assertTrue(personal.isUnlocked)
        assertTrue(personal.shellAccessible)

        val ps = profiles.firstOrNull { it.kind == ProfileKind.PRIVATE_SPACE }
        assertNotNull(ps)
        assertEquals(10, ps!!.userId)
        assertTrue(ps.isUnlocked)
        assertTrue(ps.shellAccessible)

        val wp = profiles.firstOrNull { it.kind == ProfileKind.WORK_PROFILE }
        assertNotNull(wp)
        assertEquals(11, wp!!.userId)
        assertTrue(wp.isUnlocked)
        assertFalse(wp.shellAccessible)
    }

    @Test
    fun detectsLockedPrivateSpace() {
        val dumpsys = """
              UserInfo{10:Private space:1010} serialNo=15 isPrimary=false parentId=0
                Type: android.os.usertype.profile.PRIVATE
                State: RUNNING_LOCKED
        """.trimIndent()

        val ps = ProfileHelper.parseProfilesFromDumpsysUser(dumpsys).single()
        assertEquals(ProfileKind.PRIVATE_SPACE, ps.kind)
        assertFalse(ps.isUnlocked)
        assertTrue(ps.shellAccessible)
    }

    @Test
    fun encodesAndDecodesProfileEntryKeysBackwardsCompatibly() {
        assertEquals("com.spotify.music", ProfileHelper.encodeEntryKey("com.spotify.music", 0))
        assertEquals(0 to "com.spotify.music", ProfileHelper.decodeEntryKey("com.spotify.music"))

        assertEquals("10:com.onepassword.android", ProfileHelper.encodeEntryKey("com.onepassword.android", 10))
        assertEquals(10 to "com.onepassword.android", ProfileHelper.decodeEntryKey("10:com.onepassword.android"))
    }

    @Test
    fun parsesPackagePathsFromCmdPackageOutput() {
        val lines = listOf(
            "package:/data/app/~~abc==/com.onepassword.android-xyz==/base.apk=com.onepassword.android",
            "package:/data/app/~~def==/com.Slack-123==/base.apk=com.Slack",
            "Error: ignoring line",
        )
        val parsed = ProfileHelper.parsePackageWithPathLines(lines)
        assertEquals(2, parsed.size)
        assertEquals("/data/app/~~abc==/com.onepassword.android-xyz==/base.apk", parsed["com.onepassword.android"])
        assertEquals("/data/app/~~def==/com.Slack-123==/base.apk", parsed["com.Slack"])
    }
}
