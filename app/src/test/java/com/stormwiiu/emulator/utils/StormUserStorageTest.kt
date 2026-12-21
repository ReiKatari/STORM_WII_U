package com.stormwiiu.emulator.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StormUserStorageTest {
    @Test
    fun rootFolderAndStandardSubdirsMatchE317Contract() {
        assertEquals("STORM WII U", StormUserStorage.ROOT_FOLDER_NAME)
        val required = listOf(
            "bios", "saves", "states", "cheats", "covers", "screenshots",
            "shaders", "bezels", "roms", "logs", "settings", "drivers", "cache",
        )
        for (sub in required) {
            assertTrue("Missing standard subdir: $sub", sub in StormUserStorage.STANDARD_SUBDIRS)
        }
        assertEquals(required.size, StormUserStorage.STANDARD_SUBDIRS.toSet().size)
    }
}
