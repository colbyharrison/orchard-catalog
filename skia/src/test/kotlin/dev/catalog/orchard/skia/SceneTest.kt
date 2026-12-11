package dev.catalog.orchard.skia

import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SceneTest {
    private val faces = Faces.load()

    @Test
    fun counterDrawsTheSeasonPileFromTheCatalogSpec() {
        val page = loadCatalogPage(repoRoot(), "counter")
        assertEquals(4, page.spec.catalogVersion)
        val scene = layoutPage(page.spec, page.state, 440f, faces)
        assertNotNull(scene)
        val texts = scene.walk().filterIsInstance<TextRun>().map { it.text }
        assertTrue("The counter" in texts)
        assertTrue(texts.any { it.startsWith("Persimmons") })
        assertTrue(texts.none { it.startsWith("Nothing is held") })

        val buttons = scene.walk().filterIsInstance<ButtonBox>()
        val season = buttons.single { it.label == "In season" }
        val held = buttons.single { it.label == "Held" }
        val gap = held.x - (season.x + season.width)
        assertTrue(gap in 7.9f..8.1f, "gap was $gap")
        assertEquals(Paper.leafSoft, season.fill)
        assertEquals(Paper.leaf, season.labelColor)
        assertTrue(season.enabled)

        val title = scene.walk().filterIsInstance<TextRun>().single { it.text == "The counter" }
        assertEquals(Paper.ink, title.color)
        assertEquals(32f, title.fontSize)
        val switcher = scene.walk().filterIsInstance<StackBox>().first { box ->
            box.children.filterIsInstance<ButtonBox>().size == 2
        }
        val below = switcher.y - (title.y + title.height)
        assertTrue(below in 15.9f..16.1f, "title gap was $below")
        val body = scene.walk().filterIsInstance<TextRun>().single { it.text.startsWith("Persimmons") }
        assertTrue(body.y >= season.y + season.height)
    }

    @Test
    fun pressingHeldRunsSetTabAndSwapsThePile() {
        val page = loadCatalogPage(repoRoot(), "counter")
        val scene = layoutPage(page.spec, page.state, 440f, faces)!!
        val held = scene.walk().filterIsInstance<ButtonBox>().single { it.label == "Held" }
        val calls = hit(scene, held.x + held.width / 2f, held.y + held.height / 2f)
        assertNotNull(calls)
        assertEquals("setTab", calls.single().action)
        val next = reduce(page.state, calls, page.state).state
        assertEquals("held", next.readPath("/tab").str())
        assertEquals(false, next.readPath("/showSeason").bool())
        assertEquals(true, next.readPath("/showHeld").bool())
        val texts = layoutPage(page.spec, next, 440f, faces)!!.walk().filterIsInstance<TextRun>().map { it.text }
        assertTrue(texts.any { it.startsWith("Nothing is held") })
        assertTrue(texts.none { it.startsWith("Persimmons") })
    }

    @Test
    fun pngPaintsPaperButtonsAndTitleInk() {
        val page = loadCatalogPage(repoRoot(), "counter")
        val scene = layoutPage(page.spec, page.state, 440f, faces)!!
        val bytes = renderPng(page.spec, page.state, 440, faces, scale = 1f)
        assertEquals(0x89.toByte(), bytes[0])
        val image = ImageIO.read(ByteArrayInputStream(bytes))
        assertEquals(440, image.width)
        assertEquals(Paper.bg, image.getRGB(2, 2))
        val season = scene.walk().filterIsInstance<ButtonBox>().single { it.label == "In season" }
        val fill = image.getRGB((season.x + 10f).toInt(), (season.y + season.height / 2f).toInt())
        assertEquals(Paper.leafSoft, fill)
        val title = scene.walk().filterIsInstance<TextRun>().single { it.text == "The counter" }
        var ink = false
        for (y in title.y.toInt() until (title.y + title.height).toInt()) {
            for (x in title.x.toInt() until (title.x + minOf(title.width, 120f)).toInt()) {
                val pixel = image.getRGB(x, y)
                val red = pixel shr 16 and 0xFF
                val green = pixel shr 8 and 0xFF
                val blue = pixel and 0xFF
                if (red < 0x80 && green < 0x80 && blue < 0x80) ink = true
            }
        }
        assertTrue(ink, "title glyphs were not painted")
        val heldState = reduce(
            page.state,
            listOf(ActionCall("setTab", Jv.Obj(mapOf("tab" to Jv.Str("held"))))),
            page.state,
        ).state
        val heldBytes = renderPng(page.spec, heldState, 440, faces, scale = 1f)
        assertFalse(bytes.contentEquals(heldBytes))
    }

    @Test
    fun primaryButtonWritesStateAndQuietButtonDiffers() {
        val spec = parseSpec(
            """
            {
              "catalogVersion": 4,
              "root": "row",
              "elements": {
                "row": {
                  "type": "Stack",
                  "props": { "direction": "horizontal", "gap": "sm", "align": "center" },
                  "children": ["go", "later"]
                },
                "go": {
                  "type": "Button",
                  "props": { "label": "Order" },
                  "on": { "press": { "action": "setState", "params": { "path": "/n", "value": "1" } } }
                },
                "later": {
                  "type": "Button",
                  "props": { "label": "Later", "style": "quiet" },
                  "on": { "press": { "action": "setState", "params": { "path": "/n", "value": "0" } } }
                }
              }
            }
            """.trimIndent(),
        )
        val state = Jv.Obj(emptyMap())
        val scene = layoutPage(spec, state, 440f, faces)!!
        val go = scene.walk().filterIsInstance<ButtonBox>().single { it.label == "Order" }
        val later = scene.walk().filterIsInstance<ButtonBox>().single { it.label == "Later" }
        assertEquals(Paper.accent, go.fill)
        assertEquals(Paper.accentInk, go.labelColor)
        assertEquals(Paper.leafSoft, later.fill)
        assertTrue(later.x > go.x + go.width)
        val calls = hit(scene, go.x + go.width / 2f, go.y + go.height / 2f)
        assertNotNull(calls)
        val next = reduce(state, calls, state).state
        assertEquals("1", next.readPath("/n").str())
    }

    @Test
    fun themeRecolorsTextAndUnknownTypesAreSkipped() {
        val spec = parseSpec(
            """
            {
              "catalogVersion": 4,
              "root": "screen",
              "elements": {
                "screen": {
                  "type": "Stack",
                  "props": { "direction": "vertical", "gap": "sm", "theme": "night" },
                  "children": ["title", "badge", "note"]
                },
                "title": { "type": "Text", "props": { "text": "Night stall", "style": "title" } },
                "badge": { "type": "Badge", "props": { "text": "New" } },
                "note": { "type": "Text", "props": { "text": "Still open", "style": "caption" } }
              }
            }
            """.trimIndent(),
        )
        val scene = layoutPage(spec, Jv.Obj(emptyMap()), 440f, faces)!!
        val texts = scene.walk().filterIsInstance<TextRun>()
        assertEquals(listOf("Night stall", "Still open"), texts.map { it.text })
        assertEquals(Night.ink, texts[0].color)
        assertEquals(Night.muted, texts[1].color)
        val card = scene.walk().filterIsInstance<StackBox>().first { it.fill == Night.bg }
        assertEquals(20f, card.radius)
    }

    @Test
    fun textWrapsGrowEllipsizesAndCenterAligns() {
        val spec = parseSpec(
            """
            {
              "catalogVersion": 4,
              "root": "screen",
              "elements": {
                "screen": {
                  "type": "Stack",
                  "props": { "direction": "vertical", "gap": "md" },
                  "children": ["copy", "row", "plus"]
                },
                "copy": {
                  "type": "Text",
                  "props": { "text": "Persimmons, figs, and pears. Still on the table.", "style": "body" }
                },
                "row": {
                  "type": "Stack",
                  "props": { "direction": "horizontal", "gap": "sm", "align": "center" },
                  "children": ["long", "ok", "title"]
                },
                "long": {
                  "type": "Text",
                  "props": { "text": "Hello from the orchard stall this line is long", "style": "body", "grow": true }
                },
                "ok": {
                  "type": "Button",
                  "props": { "label": "Ok" },
                  "on": { "press": { "action": "setState", "params": { "path": "/ok", "value": true } } }
                },
                "title": { "type": "Text", "props": { "text": "Hi", "style": "title" } },
                "plus": {
                  "type": "Button",
                  "props": { "label": "+", "enabled": false },
                  "on": { "press": { "action": "setState", "params": { "path": "/n", "value": "1" } } }
                }
              }
            }
            """.trimIndent(),
        )
        val scene = layoutPage(spec, Jv.Obj(emptyMap()), 220f, faces)!!
        val copy = scene.walk().filterIsInstance<TextRun>().single { it.text.startsWith("Persimmons") }
        assertTrue(copy.lines.size > 1, "expected wrap, got ${copy.lines}")
        assertEquals(copy.text, copy.lines.joinToString(" "))
        val grown = scene.walk().filterIsInstance<TextRun>().single { it.text.startsWith("Hello") }
        assertEquals(1, grown.lines.size)
        assertTrue(grown.lines.single().endsWith("…"))
        assertTrue(grown.lines.single().length < grown.text.length)
        val title = scene.walk().filterIsInstance<TextRun>().single { it.text == "Hi" }
        val button = scene.walk().filterIsInstance<ButtonBox>().single { it.label == "Ok" }
        assertTrue(title.y > button.y, "title y ${title.y} button y ${button.y}")
        val plus = scene.walk().filterIsInstance<ButtonBox>().single { it.label == "+" }
        assertTrue(plus.icon)
        assertEquals(44f, plus.width)
        assertEquals(44f, plus.height)
        assertFalse(plus.enabled)
        assertNull(hit(scene, plus.x + plus.width / 2f, plus.y + plus.height / 2f))
    }
}
