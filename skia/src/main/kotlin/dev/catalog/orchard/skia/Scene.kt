package dev.catalog.orchard.skia

import java.io.File
import kotlin.math.max
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontEdging
import org.jetbrains.skia.FontHinting
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontSlant
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.FontWidth
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Surface
import org.jetbrains.skia.TextLine
import org.jetbrains.skia.Typeface

data class Palette(
    val bg: Int,
    val surface: Int,
    val ink: Int,
    val muted: Int,
    val line: Int,
    val accent: Int,
    val accentInk: Int,
    val leaf: Int,
    val leafSoft: Int,
)

val Paper = Palette(
    bg = 0xFFF3ECDF.toInt(),
    surface = 0xFFFFFAF3.toInt(),
    ink = 0xFF241C16.toInt(),
    muted = 0xFF7A6D60.toInt(),
    line = 0xFFE4D8C8.toInt(),
    accent = 0xFFD4532B.toInt(),
    accentInk = 0xFFFFFAF3.toInt(),
    leaf = 0xFF355E45.toInt(),
    leafSoft = 0xFFE5EFE8.toInt(),
)

val Night = Palette(
    bg = 0xFF1C1916.toInt(),
    surface = 0xFF2A2420.toInt(),
    ink = 0xFFF3ECDF.toInt(),
    muted = 0xFFB5A89C.toInt(),
    line = 0xFF3D342C.toInt(),
    accent = 0xFFE07A4C.toInt(),
    accentInk = 0xFF1C1916.toInt(),
    leaf = 0xFF9DCCB0.toInt(),
    leafSoft = 0xFF24382E.toInt(),
)

val Leaf = Palette(
    bg = 0xFFE7F0E4.toInt(),
    surface = 0xFFF7FBF4.toInt(),
    ink = 0xFF1C2A1F.toInt(),
    muted = 0xFF5D6E60.toInt(),
    line = 0xFFC9D9C4.toInt(),
    accent = 0xFF2F6B4F.toInt(),
    accentInk = 0xFFF7FBF4.toInt(),
    leaf = 0xFF1E4A34.toInt(),
    leafSoft = 0xFFD5E6D4.toInt(),
)

const val PagePadding = 24f

class Faces(
    private val regular: Typeface,
    private val medium: Typeface,
    private val semiBold: Typeface,
) {
    private val cache = HashMap<Pair<Int, Float>, Font>()

    fun font(weight: Int, size: Float): Font = cache.getOrPut(weight to size) {
        val face = when {
            weight >= 600 -> semiBold
            weight >= 500 -> medium
            else -> regular
        }
        Font(face, size).apply {
            edging = FontEdging.ANTI_ALIAS
            hinting = FontHinting.NONE
        }
    }

    companion object {
        fun load(): Faces = Faces(
            regular = face(400, listOf(
                "/usr/share/fonts/truetype/macos/Inter-Regular.ttf",
                "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
                "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
            )),
            medium = face(500, listOf(
                "/usr/share/fonts/truetype/macos/Inter-Medium.ttf",
                "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf",
            )),
            semiBold = face(600, listOf(
                "/usr/share/fonts/truetype/macos/Inter-SemiBold.ttf",
                "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf",
            )),
        )
    }
}

private val families = listOf("Inter", "Liberation Sans", "DejaVu Sans", "Noto Sans", "Segoe UI")

private fun face(weight: Int, files: List<String>): Typeface {
    val style = FontStyle(weight, FontWidth.NORMAL, FontSlant.UPRIGHT)
    val manager = FontMgr.default
    for (family in families) {
        val matched = manager.matchFamilyStyle(family, style)
        if (matched != null) return matched
    }
    for (path in files) {
        if (!File(path).isFile) continue
        val loaded = manager.makeFromFile(path)
        if (loaded != null) return loaded
    }
    return manager.matchFamilyStyle(null, style) ?: Typeface.makeEmpty()
}

private inline fun List<Drawn>.sumOfFloat(select: (Drawn) -> Float): Float {
    var sum = 0f
    for (node in this) sum += select(node)
    return sum
}

private fun Font.widthOf(text: String): Float {
    if (text.isEmpty()) return 0f
    return TextLine.make(text, this).use { it.width }
}

sealed interface Drawn {
    val x: Float
    val y: Float
    val width: Float
    val height: Float
    fun offset(dx: Float, dy: Float): Drawn
}

data class StackBox(
    override val x: Float,
    override val y: Float,
    override val width: Float,
    override val height: Float,
    val fill: Int?,
    val radius: Float,
    val press: List<ActionCall>,
    val children: List<Drawn>,
) : Drawn {
    override fun offset(dx: Float, dy: Float) = copy(
        x = x + dx,
        y = y + dy,
        children = children.map { it.offset(dx, dy) },
    )
}

data class TextRun(
    override val x: Float,
    override val y: Float,
    override val width: Float,
    override val height: Float,
    val text: String,
    val lines: List<String>,
    val color: Int,
    val fontSize: Float,
    val weight: Int,
    val lineHeight: Float,
) : Drawn {
    override fun offset(dx: Float, dy: Float) = copy(x = x + dx, y = y + dy)
}

data class ButtonBox(
    override val x: Float,
    override val y: Float,
    override val width: Float,
    override val height: Float,
    val label: String,
    val fill: Int,
    val labelColor: Int,
    val icon: Boolean,
    val enabled: Boolean,
    val press: List<ActionCall>,
) : Drawn {
    override fun offset(dx: Float, dy: Float) = copy(x = x + dx, y = y + dy)
}

fun Drawn.walk(): List<Drawn> = when (this) {
    is StackBox -> listOf(this) + children.flatMap { it.walk() }
    else -> listOf(this)
}

fun layoutPage(spec: Spec, scope: Jv, width: Float, faces: Faces): Drawn? {
    val inner = (width - PagePadding * 2f).coerceAtLeast(0f)
    val node = layoutElement(spec, spec.root, scope, 0f, 0f, inner, stretch = true, Paper, faces, emptySet())
    return node?.offset(PagePadding, PagePadding)
}

fun pageHeight(root: Drawn?): Float =
    if (root == null) PagePadding * 2f else root.y + root.height + PagePadding

fun hit(node: Drawn, x: Float, y: Float): List<ActionCall>? {
    val found = findHit(node, x, y) ?: return null
    return found.takeIf { it.isNotEmpty() }
}

private fun findHit(node: Drawn, x: Float, y: Float): List<ActionCall>? {
    if (x < node.x || y < node.y || x >= node.x + node.width || y >= node.y + node.height) return null
    return when (node) {
        is StackBox -> {
            for (child in node.children.asReversed()) {
                val nested = findHit(child, x, y)
                if (nested != null) return nested
            }
            if (node.press.isNotEmpty()) node.press else null
        }
        is ButtonBox -> if (node.enabled) node.press else emptyList()
        is TextRun -> null
    }
}

fun draw(canvas: Canvas, node: Drawn, faces: Faces) {
    when (node) {
        is StackBox -> drawStack(canvas, node, faces)
        is TextRun -> drawText(canvas, node, faces)
        is ButtonBox -> drawButton(canvas, node, faces)
    }
}

fun renderPng(spec: Spec, scope: Jv, width: Int, faces: Faces, scale: Float = 1f): ByteArray {
    val root = layoutPage(spec, scope, width.toFloat(), faces)
    val logicalHeight = pageHeight(root)
    val pixelsW = max(1, (width * scale).toInt())
    val pixelsH = max(1, (logicalHeight * scale).toInt())
    val surface = Surface.makeRasterN32Premul(pixelsW, pixelsH)
    try {
        val canvas = surface.canvas
        canvas.clear(Paper.bg)
        canvas.scale(scale, scale)
        if (root != null) draw(canvas, root, faces)
        val image = surface.makeImageSnapshot()
        try {
            val data = image.encodeToData(EncodedImageFormat.PNG) ?: error("Could not encode PNG")
            try {
                return data.bytes
            } finally {
                data.close()
            }
        } finally {
            image.close()
        }
    } finally {
        surface.close()
    }
}

private data class Look(val size: Float, val lineHeight: Float, val weight: Int, val color: Int)

private fun lookFor(style: String?, palette: Palette): Look = when (style) {
    "title" -> Look(32f, 36f, 600, palette.ink)
    "caption" -> Look(14f, 18f, 400, palette.muted)
    "price" -> Look(14f, 18f, 500, palette.leaf)
    else -> Look(16f, 22f, 400, palette.ink)
}

private fun layoutElement(
    spec: Spec,
    id: String,
    scope: Jv,
    x: Float,
    y: Float,
    maxWidth: Float,
    stretch: Boolean,
    palette: Palette,
    faces: Faces,
    seen: Set<String>,
): Drawn? {
    if (id in seen) return null
    val element = spec.elements[id] ?: return null
    if (!shown(element, scope)) return null
    val next = seen + id
    return when (element.type) {
        "Stack" -> layoutStack(spec, element, scope, x, y, maxWidth, stretch, palette, faces, next)
        "Text" -> layoutText(element, scope, x, y, maxWidth, palette, faces)
        "Button" -> layoutButton(element, scope, x, y, palette, faces)
        else -> null
    }
}

private data class Slot(val id: String, val grow: Boolean)

private fun slotsOf(spec: Spec, element: ElementNode, scope: Jv, seen: Set<String>): List<Slot> =
    element.children.mapNotNull { id ->
        if (id in seen) return@mapNotNull null
        val child = spec.elements[id] ?: return@mapNotNull null
        if (!shown(child, scope)) return@mapNotNull null
        Slot(id, prop(child, "grow", scope).bool() == true)
    }

private fun layoutStack(
    spec: Spec,
    element: ElementNode,
    scope: Jv,
    x: Float,
    y: Float,
    maxWidth: Float,
    stretch: Boolean,
    palette: Palette,
    faces: Faces,
    seen: Set<String>,
): StackBox {
    val themeName = prop(element, "theme", scope).str()
    val childPalette = when (themeName) {
        "paper" -> Paper
        "night" -> Night
        "leaf" -> Leaf
        else -> palette
    }
    val themed = themeName == "paper" || themeName == "night" || themeName == "leaf"
    val style = prop(element, "style", scope).str()
    val card = style == "plain" || style == "selected"
    val pad = (if (themed) 12f else 0f) + (if (card) 8f else 0f)
    val horizontal = prop(element, "direction", scope).str() == "horizontal"
    val gap = when (prop(element, "gap", scope).str()) {
        "sm" -> 8f
        "lg" -> 24f
        else -> 16f
    }
    val center = horizontal && prop(element, "align", scope).str() == "center"
    val innerW = (maxWidth - pad * 2f).coerceAtLeast(0f)
    val slots = slotsOf(spec, element, scope, seen)
    val laid = layoutChildren(spec, slots, scope, innerW, horizontal, gap, childPalette, faces, seen)
    val radius = if (themed || card || element.press.isNotEmpty()) 20f else 0f
    val fill = when {
        element.press.isNotEmpty() && style == "selected" -> childPalette.leafSoft
        element.press.isNotEmpty() -> childPalette.surface
        themed -> childPalette.bg
        else -> null
    }
    val positioned = if (horizontal) placeRow(laid, x, y, pad, gap, center) else placeColumn(laid, x, y, pad, gap)
    val contentMain = if (laid.isEmpty()) {
        0f
    } else {
        val sum = if (horizontal) laid.sumOfFloat { it.width } else laid.sumOfFloat { it.height }
        sum + gap * (laid.size - 1)
    }
    val cross = if (horizontal) laid.maxOfOrNull { it.height } ?: 0f else laid.maxOfOrNull { it.width } ?: 0f
    val naturalWidth = (if (horizontal) contentMain else cross) + pad * 2f
    val width = if (stretch) maxWidth else naturalWidth.coerceAtMost(maxWidth)
    val height = (if (horizontal) cross else contentMain) + pad * 2f
    return StackBox(x, y, width, height, fill, radius, element.press, positioned)
}

private fun layoutChildren(
    spec: Spec,
    slots: List<Slot>,
    scope: Jv,
    innerW: Float,
    horizontal: Boolean,
    gap: Float,
    palette: Palette,
    faces: Faces,
    seen: Set<String>,
): List<Drawn> {
    if (!horizontal) {
        return slots.mapNotNull { slot ->
            val stretch = spec.elements[slot.id]?.type == "Stack"
            layoutElement(spec, slot.id, scope, 0f, 0f, innerW, stretch, palette, faces, seen)
        }
    }
    val fixed = slots.map { slot ->
        if (slot.grow) null
        else layoutElement(spec, slot.id, scope, 0f, 0f, innerW, stretch = false, palette, faces, seen)
    }
    val growCount = slots.count { it.grow }
    var fixedWidth = 0f
    for (node in fixed) if (node != null) fixedWidth += node.width
    val occupied = fixed.count { it != null } + growCount
    val gapTotal = if (occupied > 1) gap * (occupied - 1) else 0f
    val share = if (growCount == 0) 0f else ((innerW - fixedWidth - gapTotal) / growCount).coerceAtLeast(0f)
    return slots.mapIndexedNotNull { index, slot ->
        if (slot.grow) layoutElement(spec, slot.id, scope, 0f, 0f, share, stretch = false, palette, faces, seen)
        else fixed[index]
    }
}

private fun placeColumn(nodes: List<Drawn>, x: Float, y: Float, pad: Float, gap: Float): List<Drawn> {
    var cursor = 0f
    return nodes.mapIndexed { index, node ->
        val top = cursor
        cursor += node.height
        if (index != nodes.lastIndex) cursor += gap
        node.offset((x + pad) - node.x, (y + pad + top) - node.y)
    }
}

private fun placeRow(
    nodes: List<Drawn>,
    x: Float,
    y: Float,
    pad: Float,
    gap: Float,
    center: Boolean,
): List<Drawn> {
    val rowH = nodes.maxOfOrNull { it.height } ?: 0f
    var cursor = 0f
    return nodes.mapIndexed { index, node ->
        val left = cursor
        cursor += node.width
        if (index != nodes.lastIndex) cursor += gap
        val top = if (center) (rowH - node.height) / 2f else 0f
        node.offset((x + pad + left) - node.x, (y + pad + top) - node.y)
    }
}

private fun layoutText(
    element: ElementNode,
    scope: Jv,
    x: Float,
    y: Float,
    maxWidth: Float,
    palette: Palette,
    faces: Faces,
): TextRun? {
    val value = resolveValue(element.props.v["text"] ?: Jv.Nil, scope).text()
    if (value.isEmpty()) return null
    val look = lookFor(prop(element, "style", scope).str(), palette)
    val font = faces.font(look.weight, look.size)
    val grow = prop(element, "grow", scope).bool() == true
    val lines: List<String>
    val width: Float
    if (grow) {
        lines = listOf(ellipsize(value, font, maxWidth))
        width = maxWidth
    } else {
        lines = wrap(value, font, maxWidth)
        width = lines.maxOf { font.widthOf(it) }
    }
    return TextRun(
        x = x,
        y = y,
        width = width,
        height = look.lineHeight * lines.size,
        text = value,
        lines = lines,
        color = look.color,
        fontSize = look.size,
        weight = look.weight,
        lineHeight = look.lineHeight,
    )
}

private fun layoutButton(
    element: ElementNode,
    scope: Jv,
    x: Float,
    y: Float,
    palette: Palette,
    faces: Faces,
): ButtonBox {
    val label = prop(element, "label", scope).text()
    val quiet = prop(element, "style", scope).str() == "quiet"
    val icon = label.length <= 2
    val enabledValue = element.props.v["enabled"]
    val enabled = (enabledValue == null || resolveValue(enabledValue, scope).bool() != false) &&
        element.press.isNotEmpty()
    val font = faces.font(if (icon) 600 else 400, if (icon) 32f else 16f)
    val textWidth = font.widthOf(label)
    val metrics = font.metrics
    val textHeight = metrics.descent - metrics.ascent
    val width = if (icon) 44f else textWidth + 48f
    val height = if (icon) 44f else max(40f, textHeight + 16f)
    return ButtonBox(
        x = x,
        y = y,
        width = width,
        height = height,
        label = label,
        fill = if (quiet) palette.leafSoft else palette.accent,
        labelColor = if (quiet) palette.leaf else palette.accentInk,
        icon = icon,
        enabled = enabled,
        press = element.press,
    )
}

private fun wrap(text: String, font: Font, maxWidth: Float): List<String> {
    if (maxWidth <= 0f) return listOf(text)
    val lines = mutableListOf<String>()
    var current = ""
    for (word in text.split(' ')) {
        val trial = if (current.isEmpty()) word else "$current $word"
        if (current.isEmpty() || font.widthOf(trial) <= maxWidth) current = trial
        else {
            lines += current
            current = word
        }
    }
    if (current.isNotEmpty() || lines.isEmpty()) lines += current
    return lines
}

private fun ellipsize(text: String, font: Font, maxWidth: Float): String {
    if (font.widthOf(text) <= maxWidth) return text
    val ellipsis = "…"
    if (font.widthOf(ellipsis) > maxWidth) return ""
    var low = 0
    var high = text.length
    while (low < high) {
        val mid = (low + high + 1) / 2
        if (font.widthOf(text.take(mid) + ellipsis) <= maxWidth) low = mid else high = mid - 1
    }
    return text.take(low) + ellipsis
}

private fun drawStack(canvas: Canvas, node: StackBox, faces: Faces) {
    val clip = node.radius > 0f && node.width > 0f && node.height > 0f
    if (clip) {
        canvas.save()
        canvas.clipRRect(RRect.makeXYWH(node.x, node.y, node.width, node.height, node.radius), true)
    }
    if (node.fill != null && node.width > 0f && node.height > 0f) {
        fill(node.fill) { paint ->
            canvas.drawRRect(RRect.makeXYWH(node.x, node.y, node.width, node.height, node.radius), paint)
        }
    }
    node.children.forEach { draw(canvas, it, faces) }
    if (clip) canvas.restore()
}

private fun drawText(canvas: Canvas, node: TextRun, faces: Faces) {
    val font = faces.font(node.weight, node.fontSize)
    val metrics = font.metrics
    fill(node.color) { paint ->
        var top = node.y
        for (line in node.lines) {
            if (line.isNotEmpty()) canvas.drawString(line, node.x, top - metrics.ascent, font, paint)
            top += node.lineHeight
        }
    }
}

private fun drawButton(canvas: Canvas, node: ButtonBox, faces: Faces) {
    val alpha = if (node.enabled) 255 else 0x66
    val rect = RRect.makePillXYWH(node.x, node.y, node.width, node.height)
    canvas.save()
    canvas.clipRRect(rect, true)
    fill(node.fill.withAlpha(alpha)) { paint ->
        canvas.drawRRect(rect, paint)
    }
    val font = faces.font(if (node.icon) 600 else 400, if (node.icon) 32f else 16f)
    val textWidth = font.widthOf(node.label)
    val metrics = font.metrics
    val baseline = node.y + (node.height - (metrics.descent - metrics.ascent)) / 2f - metrics.ascent
    val left = node.x + (node.width - textWidth) / 2f
    fill(node.labelColor.withAlpha(alpha)) { paint ->
        canvas.drawString(node.label, left, baseline, font, paint)
    }
    canvas.restore()
}

private fun Int.withAlpha(alpha: Int): Int = (this and 0x00FFFFFF) or (alpha shl 24)

private inline fun fill(color: Int, block: (Paint) -> Unit) {
    Paint().use { paint ->
        paint.isAntiAlias = true
        paint.mode = PaintMode.FILL
        paint.color = color
        block(paint)
    }
}
