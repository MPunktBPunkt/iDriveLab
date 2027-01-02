package lab.idrive.basic

import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import javax.xml.parsers.DocumentBuilderFactory

class StringsXmlPlaceholderTest {
    private val projectRes = Path.of("src/main/res")

    @TestFactory
    fun `placeholder indices are not mixed with unnumbered specs`(): List<DynamicTest> {
        val files = listOf(
            "values/strings.xml" to "de",
            "values-en/strings.xml" to "en",
        )
        return files.flatMap { (rel, tag) ->
            loadStrings(projectRes.resolve(rel)).map { (name, value) ->
                DynamicTest.dynamicTest("$tag:$name") {
                    assertPlaceholderStyle(name, value)
                }
            }
        }
    }

    @Test
    fun navi_geo_confirm_body_formats_with_name_and_coordinates() {
        val de = loadStrings(projectRes.resolve("values/strings.xml"))["navi_geo_confirm_body"]!!
        val en = loadStrings(projectRes.resolve("values-en/strings.xml"))["navi_geo_confirm_body"]!!
        assertDoesNotThrow {
            java.lang.String.format(de, "LabTest", 54.12, 11.25)
            java.lang.String.format(en, "LabTest", 54.12, 11.25)
        }
    }

    private fun assertPlaceholderStyle(name: String, raw: String) {
        val value = raw.replace("%%", "\u0000")
        val specs = FORMAT_SPEC.findAll(value).toList()
        if (specs.size <= 1) return
        val positional = specs.count { it.groupValues[1].isNotEmpty() }
        val plain = specs.size - positional
        assertTrue(plain == 0) {
            "$name mixes numbered and unnumbered placeholders: $raw"
        }
    }

    private fun loadStrings(path: Path): Map<String, String> {
        val xml = Files.readString(path)
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(xml.byteInputStream())
        val map = linkedMapOf<String, String>()
        val nodes = doc.getElementsByTagName("string")
        for (i in 0 until nodes.length) {
            val node = nodes.item(i)
            val name = node.attributes.getNamedItem("name").textContent
            map[name] = node.textContent
        }
        return map
    }

    companion object {
        private val FORMAT_SPEC = Regex("%(\\d+\\$)?[-#+ 0,(]*\\d*(?:\\.\\d+)?[dhoxefgscn%]")
    }
}