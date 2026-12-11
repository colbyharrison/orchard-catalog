package dev.catalog.orchard.skia

import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.io.File
import javax.swing.JFrame
import javax.swing.SwingUtilities
import javax.swing.WindowConstants
import org.jetbrains.skia.Canvas
import org.jetbrains.skiko.SkiaLayer
import org.jetbrains.skiko.SkikoRenderDelegate

private const val HELP = """
Paints an orchard spec with Skia. Stack, Text, and Button are drawn.
Other primitives are skipped.

  ./gradlew -p skia run --args="--page counter"
  ./gradlew -p skia run --args="--page counter --png counter.png"
  ./gradlew -p skia run --args="--page counter --tab held --png held.png"

--page   spec name under app/src/main/assets/specs (default counter)
--png    write a PNG and exit
--width  page width in px (default 440)
--tab    starting tab for the counter spec: season or held
"""

fun main(args: Array<String>) {
    var page = "counter"
    var png: String? = null
    var width = 440
    var tab: String? = null
    var index = 0
    while (index < args.size) {
        when (val arg = args[index]) {
            "--help", "-h" -> {
                print(HELP.trimIndent())
                println()
                return
            }
            "--page" -> page = args[++index]
            "--png" -> png = args[++index]
            "--width" -> width = args[++index].toInt()
            "--tab" -> tab = args[++index]
            else -> error("Unknown argument $arg")
        }
        index++
    }

    val root = repoRoot()
    val loaded = loadCatalogPage(root, page)
    var state = loaded.state
    if (tab != null) {
        state = reduce(
            state,
            listOf(ActionCall("setTab", Jv.Obj(mapOf("tab" to Jv.Str(tab))))),
            state,
        ).state
    }
    val pending = loaded.spec.elements.values
        .map { it.type }
        .filter { it.isNotEmpty() && it !in setOf("Stack", "Text", "Button") }
        .distinct()
    println("Skia renderer · ${loaded.spec.catalogVersion} · $page")
    if (pending.isNotEmpty()) println("Not drawn in this build: ${pending.joinToString(", ")}")

    val faces = Faces.load()
    if (png != null || GraphicsEnvironment.isHeadless()) {
        val dest = File(png ?: File(root, "skia/build/preview-$page.png").path)
        dest.parentFile?.mkdirs()
        dest.writeBytes(renderPng(loaded.spec, state, width, faces, scale = 2f))
        println("Wrote ${dest.absolutePath}")
        return
    }
    SwingUtilities.invokeLater {
        openWindow(loaded.spec, state, faces, page, width)
    }
}

private class Stage(
    val spec: Spec,
    var state: Jv.Obj,
    val faces: Faces,
) {
    var scene: Drawn? = null

    fun render(canvas: Canvas, width: Float) {
        synchronized(this) {
            canvas.clear(Paper.bg)
            val next = layoutPage(spec, state, width, faces)
            scene = next
            if (next != null) draw(canvas, next, faces)
        }
    }

    fun click(x: Float, y: Float): Boolean = synchronized(this) {
        val current = scene ?: return false
        val calls = hit(current, x, y) ?: return false
        val step = reduce(state, calls, state)
        state = step.state
        if (step.skipped.isNotEmpty()) println("Not handled: ${step.skipped.joinToString(", ")}")
        true
    }
}

private fun openWindow(spec: Spec, state: Jv.Obj, faces: Faces, page: String, width: Int) {
    val stage = Stage(spec, state, faces)
    val layer = SkiaLayer()
    layer.renderDelegate = object : SkikoRenderDelegate {
        override fun onRender(canvas: Canvas, width: Int, height: Int, nanoTime: Long) {
            val scale = layer.contentScale.coerceAtLeast(1f)
            canvas.save()
            canvas.scale(scale, scale)
            stage.render(canvas, width / scale)
            canvas.restore()
        }
    }
    layer.addMouseListener(object : MouseAdapter() {
        override fun mousePressed(event: MouseEvent) {
            if (stage.click(event.x.toFloat(), event.y.toFloat())) layer.needRedraw()
        }
    })
    val frame = JFrame("Orchard · $page")
    frame.defaultCloseOperation = WindowConstants.EXIT_ON_CLOSE
    frame.layout = BorderLayout()
    frame.add(layer, BorderLayout.CENTER)
    frame.preferredSize = Dimension(width, 720)
    frame.pack()
    frame.setLocationRelativeTo(null)
    frame.isVisible = true
    layer.needRedraw()
}
