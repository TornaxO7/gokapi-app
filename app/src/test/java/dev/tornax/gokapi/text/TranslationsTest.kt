package dev.tornax.gokapi.text

import dev.tornax.gokapi.ui.Format
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import java.time.ZoneOffset
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/** Makes sure every English string has a German translation with the same placeholders. */
class TranslationsTest {

    private val res = File("src/main/res")

    private fun strings(dir: String): Map<String, Element> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(res, "$dir/strings.xml"))
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).map { nodes.item(it) as Element }.associateBy { it.getAttribute("name") }
    }

    private fun placeholders(text: String) = Regex("%\\d\\$[sd]|%%").findAll(text).map { it.value }.sorted().toList()

    @Test
    fun `german translation is complete and consistent`() {
        val en = strings("values")
        val de = strings("values-de")
        val translatable = en.filterValues { it.getAttribute("translatable") != "false" }
        val missing = translatable.keys - de.keys
        val unknown = de.keys - en.keys
        assertTrue("Missing in values-de: $missing", missing.isEmpty())
        assertTrue("Unknown keys in values-de: $unknown", unknown.isEmpty())
        for ((name, el) in translatable) {
            assertEquals("Placeholders of $name", placeholders(el.textContent), placeholders(de.getValue(name).textContent))
        }
    }

    @Test
    fun `date and size follow the locale`() {
        val epoch = 1795528800L // 2026-11-24 14:00 UTC
        assertEquals("24.11.2026, 14:00", Format.dateTime(epoch, ZoneOffset.UTC, Locale.GERMANY))
        assertTrue(Format.dateTime(epoch, ZoneOffset.UTC, Locale.US).startsWith("Nov 24, 2026"))
        assertEquals("2,4 MB", Format.bytes(2_516_582, Locale.GERMANY))
        assertEquals("2.4 MB", Format.bytes(2_516_582, Locale.US))
    }
}
