package dev.kyralabs.pingogram.core.ui.illustration

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The generated scenes against their sources in `art/illustrations` (ADR 0046, point 2): every scene of the motion spec
 * has an SVG, and each generated scene has its SVG's size, path count and path data in order. An SVG changed without
 * running `tools/illustrations/generate.py` fails here.
 */
class IllustrationSourcesTest {
    private val art = File("../../art/illustrations")

    @Test
    fun `every scene of the motion spec has an SVG, and every SVG is generated`() {
        val inSpec =
            Regex(
                "\"(s\\d+[a-c]?)\": \\{",
            ).findAll(File(art, "motion-spec.json").readText()).map { it.groupValues[1] }
        val svgs =
            art.listFiles().orEmpty().mapNotNull {
                Regex("pingogram-(s\\d+[a-c]?)\\.svg").matchEntire(it.name)?.groupValues?.get(1)
            }

        assertEquals(inSpec.toSortedSet(), svgs.toSortedSet())
        assertEquals(svgs.toSortedSet(), Illustrations.all.map { it.id }.toSortedSet())
    }

    @Test
    fun `each generated scene has its SVG's size and paths`() {
        Illustrations.all.forEach { scene ->
            val svg =
                DocumentBuilderFactory
                    .newInstance()
                    .newDocumentBuilder()
                    .parse(File(art, "pingogram-${scene.id}.svg"))
                    .documentElement
            val paths =
                svg.getElementsByTagName("path").let { list ->
                    (0 until list.length).map { list.item(it) as Element }
                }

            assertEquals(svg.getAttribute("width").toInt(), scene.frame.width, scene.id)
            assertEquals(svg.getAttribute("height").toInt(), scene.frame.height, scene.id)
            assertEquals(paths.map { it.getAttribute("d") }, scene.paths.map { it.data }, scene.id)
        }
    }
}
