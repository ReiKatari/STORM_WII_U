package com.stormwiiu.emulator

import com.stormwiiu.emulator.vulkandriver.InstalledVulkanDriver
import com.stormwiiu.emulator.vulkandriver.VulkanDriverMetaHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class StormWiiUTesterFixesTest {
    @Test
    fun vulkanDriverDetailedLabelIncludesVersionAndAuthor() {
        val drv = InstalledVulkanDriver(
            id = "test",
            driverDir = "/tmp",
            soPath = "/tmp/libvulkan_test.so",
            soFileName = "libvulkan_test.so",
            displayName = "MaliSX2",
            author = "STORM",
            driverVersion = "v2.4.1",
        )
        val label = drv.formattedDetailedLabel()
        assertTrue(label.contains("MaliSX2"))
        assertTrue(label.contains("2.4.1"))
        assertTrue(label.contains("STORM"))
    }

    @Test
    fun vulkanDriverMetaHelperReadsVersionFallback() {
        val tmp = Files.createTempDirectory("storm_vk_meta").toFile()
        try {
            val meta = tmp.resolve("meta.json")
            meta.writeText("{\"name\": \"Turnip\", \"version\": \"25.1.0\", \"author\": \"Mesa\"}")
            val parsed = VulkanDriverMetaHelper.readMetadata(tmp)
            assertEquals("Turnip", parsed.name)
            assertEquals("25.1.0", parsed.driverVersion)
            assertEquals("Mesa", parsed.author)
        } finally {
            tmp.deleteRecursively()
        }
    }
}
