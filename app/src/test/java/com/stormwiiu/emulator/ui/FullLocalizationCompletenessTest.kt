package com.stormwiiu.emulator.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Enforces 100% full localization completeness across Android XML (12 locales),
 * Android Kotlin sources, Windows Rust UI (16-language windows/ui/i18n.js), and Windows Installer (16 LangPacks).
 */
class FullLocalizationCompletenessTest {

    private val forbiddenDashes = listOf('\u2014', '\u2013', '\u2012', '\u2015')
    private val expectedAndroidDirs = listOf(
        "values",
        "values-b+es",
        "values-b+fr",
        "values-b+hi",
        "values-b+id",
        "values-b+it",
        "values-b+pt+BR",
        "values-b+ru",
        "values-b+zh+Hans",
        "values-de",
        "values-ja",
        "values-ko",
    )
    private val expectedWindowsLangs = listOf("de", "en", "es", "fr", "it", "pt-BR", "vi", "be", "ru", "uk", "ur", "ar", "hi", "bn", "ja", "zh")

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/src/main/res/values/strings.xml").isFile) {
                return cur
            }
            cur = cur.parentFile
        }
        error("Could not locate STORM WII U repository root from ${File(".").canonicalPath}")
    }

    private fun parseStringsDir(dir: File): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        val files = dir.listFiles { f -> f.isFile && f.name.startsWith("strings") && f.extension == "xml" }
            ?.sortedBy { it.name }
            ?: emptyList()
        files.forEach { file ->
            val raw = file.readText(Charsets.UTF_8)
            forbiddenDashes.forEach { ch ->
                assertFalse("Forbidden dash in ${dir.name}/${file.name}", raw.contains(ch))
            }
            val part = parseStringsXml(file)
            part.forEach { (k, v) ->
                assertFalse("Duplicate XML string key '$k' across ${dir.name}/${file.name}", map.containsKey(k))
                map[k] = v
            }
        }
        return map
    }

    private fun parseStringsXml(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val map = LinkedHashMap<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as org.w3c.dom.Element
            val name = el.getAttribute("name")
            assertFalse("Duplicate XML string key '$name' in ${file.path}", map.containsKey(name))
            map[name] = el.textContent ?: ""
        }
        return map
    }

    @Test
    fun androidHas11CompleteLocalesAndValidManifestLocaleConfig() {
        val root = resolveRepoRoot()
        val resDir = File(root, "app/src/main/res")
        val dirs = resDir.listFiles { f -> f.isDirectory && f.name.startsWith("values") }
            ?.map { it.name }?.sorted() ?: emptyList()
        assertEquals(expectedAndroidDirs, dirs)

        val localeConfig = File(root, "app/src/main/res/xml/locales_config.xml")
        assertTrue("Missing res/xml/locales_config.xml", localeConfig.isFile)
        val lcXml = localeConfig.readText(Charsets.UTF_8)
        listOf("en", "ru", "de", "fr", "es", "it", "pt-BR", "ja", "zh-Hans", "ko", "hi", "id").forEach { tag ->
            assertTrue("Missing <locale android:name=\"$tag\"/> in locales_config.xml", lcXml.contains("android:name=\"$tag\""))
        }

        val manifest = File(root, "app/src/main/AndroidManifest.xml").readText(Charsets.UTF_8)
        assertTrue("Manifest must declare android:localeConfig", manifest.contains("android:localeConfig=\"@xml/locales_config\""))

        val baseMap = parseStringsDir(File(resDir, "values"))
        assertTrue("Expected >= 1000 Android base strings", baseMap.size >= 1000)

        val usedKeys = mutableSetOf<String>()
        val keyRegex = Regex("""R\.string\.([A-Za-z0-9_]+)""")
        File(root, "app/src/main/java").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                keyRegex.findAll(file.readText(Charsets.UTF_8)).forEach { m ->
                    usedKeys += m.groupValues[1]
                }
            }

        dirs.forEach { dirName ->
            val map = parseStringsDir(File(resDir, dirName))
            assertEquals("Key parity mismatch in $dirName", baseMap.keys, map.keys)
            map.forEach { (k, v) ->
                assertTrue("Empty string '$k' in $dirName", v.isNotBlank())
            }
            val missingUsed = usedKeys - map.keys
            assertTrue("Missing R.string keys in $dirName: $missingUsed", missingUsed.isEmpty())
        }
    }

    @Test
    fun androidKotlinHasNoBilingualRuEnTablesAndNoHardcodedCyrillicUiStrings() {
        val root = resolveRepoRoot()
        listOf(
            "app/src/main/java/com/stormwiiu/emulator/ui/emulator/skin/ConsoleSkinOverlayView.kt",
            "app/src/main/java/com/stormwiiu/emulator/ui/emulator/overlay/ButtonThemeManager.kt",
            "app/src/main/java/com/stormwiiu/emulator/ui/theme/WatermelonColors.kt",
        ).forEach { rel ->
            val txt = File(root, rel).readText(Charsets.UTF_8)
            assertFalse("$rel must not contain labelRu", txt.contains("labelRu"))
            assertFalse("$rel must not contain labelEn", txt.contains("labelEn"))
        }

        val cyrillicQuoteRegex = Regex("\"([^\"\\n]*[А-Яа-яЁё][^\"\\n]*)\"")
        val allowedFiles = setOf(
            "SgwApiClient.kt",
            "SgwVersionMatcher.kt",
            "SettingsActivity.kt",
            "RomBrowserScreen.kt",
            "RomGridCard.kt",
            "FastAlphabetIndexBar.kt",
        )
        val offenders = mutableListOf<String>()
        File(root, "app/src/main/java").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                if (file.name in allowedFiles) return@forEach
                file.readLines(Charsets.UTF_8).forEachIndexed { idx, line ->
                    val s = line.trim()
                    if (s.startsWith("//") || s.startsWith("*")) return@forEachIndexed
                    cyrillicQuoteRegex.findAll(s).forEach { m ->
                        val lit = m.groupValues[1]
                        if (lit !in setOf("Русский", "А-Я", "русский", "английск")) {
                            offenders += "${file.name}:${idx + 1}: $lit"
                        }
                    }
                }
            }
        assertTrue("Unexpected hardcoded Cyrillic literals in Android UI/services: $offenders", offenders.isEmpty())

        val winAllowedFiles = setOf("tray.rs", "i18n.js")
        val winOffenders = mutableListOf<String>()
        listOf("windows/src", "windows/ui").forEach { sub ->
            File(root, sub).walkTopDown()
                .filter {
                    it.isFile && (it.extension == "rs" || it.extension == "js") &&
                        it.name !in winAllowedFiles
                }
                .forEach { file ->
                    file.readLines(Charsets.UTF_8).forEachIndexed { idx, line ->
                        val s = line.trim()
                        if (s.startsWith("//") || s.startsWith("/*") || s.startsWith("*")) return@forEachIndexed
                        cyrillicQuoteRegex.findAll(s).forEach { m ->
                            val lit = m.groupValues[1]
                            if (lit !in setOf("Русский", "А-Я")) {
                                winOffenders += "${file.name}:${idx + 1}: $lit"
                            }
                        }
                    }
                }
        }
        assertTrue("Unexpected hardcoded Cyrillic literals in Windows Rust/JS UI: $winOffenders", winOffenders.isEmpty())
    }

    @Test
    fun windowsI18nJsHas16LanguagesWithFullParityAndNoMissingReferences() {
        val root = resolveRepoRoot()
        val i18nFile = File(root, "windows/ui/i18n.js")
        assertTrue("Missing windows/ui/i18n.js", i18nFile.isFile)
        val i18nTxt = i18nFile.readText(Charsets.UTF_8)
        forbiddenDashes.forEach { ch ->
            assertFalse("Forbidden dash in windows/ui/i18n.js", i18nTxt.contains(ch))
        }
        val forbiddenBezely = Regex("""\bбезел(?:ы|ов|ам|ами|ах)\b""", RegexOption.IGNORE_CASE)
        assertFalse("Forbidden word form bezely in windows/ui/i18n.js", forbiddenBezely.containsMatchIn(i18nTxt))

        val langStart = Regex("^\\s*\"([a-z]{2}(?:-[A-Za-z]+)?)\"\\s*:\\s*\\{\\s*$")
        val langEnd = Regex("^\\s*\\},?\\s*$")
        val entryRegex = Regex("^\\s*\"([^\"]+)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")

        val blocks = LinkedHashMap<String, MutableMap<String, String>>()
        var curLang: String? = null
        i18nTxt.lines().forEach { line ->
            val ms = langStart.find(line)
            if (ms != null) {
                curLang = ms.groupValues[1]
                blocks[curLang!!] = LinkedHashMap()
                return@forEach
            }
            if (curLang != null) {
                if (langEnd.matches(line)) {
                    curLang = null
                    return@forEach
                }
                val me = entryRegex.find(line)
                if (me != null) {
                    val k = me.groupValues[1]
                    val v = me.groupValues[2]
                    assertFalse("Duplicate key '$k' in i18n.js[$curLang]", blocks[curLang]!!.containsKey(k))
                    assertTrue("Empty value for '$k' in i18n.js[$curLang]", v.isNotBlank())
                    blocks[curLang]!![k] = v
                }
            }
        }

        assertEquals(expectedWindowsLangs.toSet(), blocks.keys)
        val enKeys = blocks["en"]!!.keys
        assertTrue("Expected >= 250 Windows i18n.js keys (found ${enKeys.size})", enKeys.size >= 250)
        blocks.forEach { (lang, dict) ->
            assertEquals("Key parity mismatch in i18n.js[$lang]", enKeys, dict.keys)
        }

        val tCallRegex = Regex("""\bthis\.t\(\s*"([A-Za-z0-9_]+)"\s*[,)]""")
        val labelKeyRegex = Regex("labelKey\\s*:\\s*\"([A-Za-z0-9_]+)\"")
        val dataI18nRegex = Regex("data-i18n=\"([A-Za-z0-9_]+)\"")
        val missingRefs = mutableListOf<String>()
        listOf("windows/ui/app.js", "windows/ui/guide.js", "windows/ui/shaders.js", "windows/ui/viewport.js", "windows/ui/index.html")
            .forEach { rel ->
                val f = File(root, rel)
                if (!f.isFile) return@forEach
                val src = f.readText(Charsets.UTF_8)
                listOf(tCallRegex, labelKeyRegex, dataI18nRegex).forEach { re ->
                    re.findAll(src).forEach { m ->
                        val k = m.groupValues[1]
                        if (k !in enKeys) missingRefs += "${f.name}:$k"
                    }
                }
            }
        assertTrue("Missing i18n.js keys referenced in Windows UI: $missingRefs", missingRefs.isEmpty())
    }

    @Test
    fun windowsInstallerHas16LanguagesWithFullEntryParityAndMatchesCargoVersion() {
        val root = resolveRepoRoot()
        val cargoToml = File(root, "windows/Cargo.toml").readText(Charsets.UTF_8)
        assertTrue("windows/Cargo.toml must declare version = \"1.3.14\"", cargoToml.contains("version = \"1.3.14\""))

        val instFile = File(root, "windows/installer/Program.cs")
        val instTxt = instFile.readText(Charsets.UTF_8)
        assertTrue("Program.cs must declare AppVersion = \"1.3.14\"", instTxt.contains("private const string AppVersion = \"1.3.14\";"))
        forbiddenDashes.forEach { ch ->
            assertFalse("Forbidden dash in Program.cs", instTxt.contains(ch))
        }
        val forbiddenBezely = Regex("""\bбезел(?:ы|ов|ам|ами|ах)\b""", RegexOption.IGNORE_CASE)
        assertFalse("Forbidden word form bezely in Program.cs", forbiddenBezely.containsMatchIn(instTxt))

        val langPackRegex = Regex("""new\s+LangPack\(\s*"([a-z]{2}(?:-[A-Za-z]+)?)"\s*,\s*"([^"]+)"\s*,\s*(true|false)\s*,""")
        val foundLangs = langPackRegex.findAll(instTxt).map { it.groupValues[1] }.toList()
        assertEquals(expectedWindowsLangs, foundLangs)
    }
}
