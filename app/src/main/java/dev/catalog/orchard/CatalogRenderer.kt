package dev.catalog.orchard

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter

private val CardShape = RoundedCornerShape(20.dp)
private val ThumbShape = RoundedCornerShape(12.dp)

@Composable
fun CatalogRenderer(
    spec: Spec,
    scope: Jv,
    onPress: (List<ActionCall>, Jv) -> Unit,
    onChange: (List<ActionCall>, Jv, String) -> Unit,
) {
    Node(spec, spec.root, scope, onPress, onChange, emptySet())
}

@Composable
private fun Node(
    spec: Spec,
    id: String,
    scope: Jv,
    onPress: (List<ActionCall>, Jv) -> Unit,
    onChange: (List<ActionCall>, Jv, String) -> Unit,
    seen: Set<String>,
    spanWidth: Boolean = true,
) {
    if (id in seen) return
    val element = spec.elements[id] ?: return
    if (!shown(element, scope)) return
    val nextSeen = seen + id
    when (element.type) {
        "Stack" -> StackView(element, spec, scope, onPress, onChange, nextSeen, spanWidth)
        "Overlay" -> OverlayView(element, spec, scope, onPress, onChange, nextSeen, spanWidth)
        "Text" -> TextView(element, scope)
        "Image" -> ImageView(element, scope)
        "Button" -> ButtonView(element, scope, onPress)
        "Field" -> FieldView(element, scope, onChange)
        "List" -> ListView(element, spec, scope, onPress, onChange, nextSeen)
    }
}

private fun shown(element: ElementNode, scope: Jv): Boolean {
    if (!element.props.v.containsKey("visible")) return true
    return resolveValue(element.props.v.getValue("visible"), scope).bool() ?: true
}

private interface ParentScope {
    val inRow: Boolean
    fun Modifier.weighted(): Modifier
}

private class RowParent(private val row: RowScope) : ParentScope {
    override val inRow = true
    override fun Modifier.weighted(): Modifier = with(row) { this@weighted.weight(1f, fill = false) }
}

private class ColumnParent(private val column: ColumnScope) : ParentScope {
    override val inRow = false
    override fun Modifier.weighted(): Modifier = with(column) { this@weighted.weight(1f, fill = false) }
}

@Composable
private fun ParentScope.emit(
    element: ElementNode,
    spec: Spec,
    scope: Jv,
    onPress: (List<ActionCall>, Jv) -> Unit,
    onChange: (List<ActionCall>, Jv, String) -> Unit,
    seen: Set<String>,
) {
    element.children.forEach { child ->
        val childElement = spec.elements[child]
        val grow = childElement != null && prop(childElement, "grow", scope).bool() == true
        if (grow) {
            Box(Modifier.weighted()) {
                Node(spec, child, scope, onPress, onChange, seen, spanWidth = true)
            }
        } else {
            Node(spec, child, scope, onPress, onChange, seen, spanWidth = !inRow)
        }
    }
}

@Composable
private fun StackView(
    element: ElementNode,
    spec: Spec,
    scope: Jv,
    onPress: (List<ActionCall>, Jv) -> Unit,
    onChange: (List<ActionCall>, Jv, String) -> Unit,
    seen: Set<String>,
    spanWidth: Boolean,
) {
    val theme = prop(element, "theme", scope).str()
    val palette = when (theme) {
        "paper" -> PaperPalette
        "night" -> NightPalette
        "leaf" -> LeafPalette
        else -> LocalPalette.current
    }
    val themed = theme == "paper" || theme == "night" || theme == "leaf"
    CompositionLocalProvider(LocalPalette provides palette) {
        val horizontal = prop(element, "direction", scope).str() == "horizontal"
        val gap = when (prop(element, "gap", scope).str()) {
            "sm" -> 8.dp
            "lg" -> 24.dp
            else -> 16.dp
        }
        val centered = prop(element, "align", scope).str() == "center"
        val style = prop(element, "style", scope).str()
        val selected = style == "selected"
        val plain = style == "plain"
        val modifier = Modifier
            .then(if (spanWidth) Modifier.fillMaxWidth() else Modifier)
            .then(if (themed) Modifier.clip(CardShape).background(palette.bg).padding(12.dp) else Modifier)
            .then(if (selected || plain) Modifier.clip(CardShape).padding(8.dp) else Modifier)
        if (element.press.isEmpty()) {
            if (horizontal) {
                Row(
                    modifier = modifier,
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = if (centered) Alignment.CenterVertically else Alignment.Top,
                ) { RowParent(this).emit(element, spec, scope, onPress, onChange, seen) }
            } else {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(gap)) {
                    ColumnParent(this).emit(element, spec, scope, onPress, onChange, seen)
                }
            }
        } else {
            Button(
                onClick = { onPress(element.press, scope) },
                modifier = modifier,
                shape = CardShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selected) palette.leafSoft else palette.surface,
                    contentColor = palette.ink,
                ),
            ) {
                if (horizontal) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = if (centered) Alignment.CenterVertically else Alignment.Top,
                    ) { RowParent(this).emit(element, spec, scope, onPress, onChange, seen) }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                        ColumnParent(this).emit(element, spec, scope, onPress, onChange, seen)
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayView(
    element: ElementNode,
    spec: Spec,
    scope: Jv,
    onPress: (List<ActionCall>, Jv) -> Unit,
    onChange: (List<ActionCall>, Jv, String) -> Unit,
    seen: Set<String>,
    spanWidth: Boolean,
) {
    // clickable, not a Button: a Button's content padding would shrink the photo under the heart.
    val tappable = if (element.press.isNotEmpty()) {
        Modifier.clickable { onPress(element.press, scope) }
    } else {
        Modifier
    }
    Box(
        Modifier
            .then(if (spanWidth) Modifier.fillMaxWidth() else Modifier)
            .then(tappable),
    ) {
        element.children.forEach { child ->
            val node = spec.elements[child] ?: return@forEach
            if (!shown(node, scope)) return@forEach
            val align = placeAlign(prop(node, "place", scope).str())
            if (align == null) {
                Node(spec, child, scope, onPress, onChange, seen, spanWidth)
            } else {
                Box(Modifier.align(align).padding(8.dp)) {
                    Node(spec, child, scope, onPress, onChange, seen, spanWidth = false)
                }
            }
        }
    }
}

private fun placeAlign(place: String?): Alignment? = when (place) {
    "topStart" -> Alignment.TopStart
    "topEnd" -> Alignment.TopEnd
    "bottomStart" -> Alignment.BottomStart
    "bottomEnd" -> Alignment.BottomEnd
    "center" -> Alignment.Center
    else -> null
}

@Composable
private fun TextView(element: ElementNode, scope: Jv) {
    val palette = LocalPalette.current
    val value = resolveValue(element.props.v["text"] ?: Jv.Nil, scope).text()
    if (value.isEmpty()) return
    val style = prop(element, "style", scope).str()
    val grow = prop(element, "grow", scope).bool() == true
    val textStyle = when (style) {
        "title" -> OrchardTheme.title
        "caption" -> OrchardTheme.caption
        "price" -> OrchardTheme.price
        else -> OrchardTheme.body
    }
    Text(
        text = value,
        style = textStyle,
        color = when (style) {
            "caption" -> palette.muted
            "price" -> palette.leaf
            else -> palette.ink
        },
        maxLines = if (grow) 1 else Int.MAX_VALUE,
        overflow = TextOverflow.Ellipsis,
        modifier = if (grow) Modifier.fillMaxWidth() else Modifier,
    )
}

@Composable
private fun ImageView(element: ElementNode, scope: Jv) {
    val key = prop(element, "image", scope).str().orEmpty()
    val frame = prop(element, "frame", scope).str()
    val modifier = when (frame) {
        "hero" -> Modifier.fillMaxWidth().height(220.dp).clip(CardShape)
        "thumb" -> Modifier.size(64.dp).clip(ThumbShape)
        "square" -> Modifier.fillMaxWidth().aspectRatio(1f).clip(ThumbShape)
        else -> Modifier.fillMaxWidth().height(112.dp).clip(ThumbShape)
    }
    if (key.isEmpty()) {
        Spacer(modifier.background(LocalPalette.current.leafSoft))
        return
    }
    Image(
        painter = rememberAsyncImagePainter("file:///android_asset/fruits/$key.jpg"),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

@Composable
private fun ButtonView(
    element: ElementNode,
    scope: Jv,
    onPress: (List<ActionCall>, Jv) -> Unit,
) {
    val palette = LocalPalette.current
    val label = prop(element, "label", scope).text()
    val quiet = prop(element, "style", scope).str() == "quiet"
    val enabledValue = element.props.v["enabled"]
    val enabled = if (enabledValue == null) true else resolveValue(enabledValue, scope).bool() != false
    val icon = label.length <= 2
    Button(
        onClick = { onPress(element.press, scope) },
        enabled = enabled && element.press.isNotEmpty(),
        shape = RoundedCornerShape(50),
        contentPadding = if (icon) PaddingValues(0.dp) else ButtonDefaults.ContentPadding,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (quiet) palette.leafSoft else palette.accent,
            contentColor = if (quiet) palette.leaf else palette.accentInk,
        ),
        modifier = if (icon) Modifier.size(44.dp) else Modifier,
    ) {
        Text(
            text = label,
            color = if (quiet) palette.leaf else palette.accentInk,
            style = if (icon) OrchardTheme.title else OrchardTheme.body,
        )
    }
}

@Composable
private fun FieldView(
    element: ElementNode,
    scope: Jv,
    onChange: (List<ActionCall>, Jv, String) -> Unit,
) {
    val palette = LocalPalette.current
    val value = prop(element, "value", scope).text()
    val placeholder = prop(element, "placeholder", scope).text()
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(element.change, scope, it) },
        placeholder = { Text(placeholder, color = palette.muted) },
        singleLine = true,
        textStyle = OrchardTheme.body.copy(color = palette.ink),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = palette.ink,
            unfocusedTextColor = palette.ink,
            cursorColor = palette.accent,
            focusedBorderColor = palette.accent,
            unfocusedBorderColor = palette.line,
            focusedContainerColor = palette.surface,
            unfocusedContainerColor = palette.surface,
            focusedPlaceholderColor = palette.muted,
            unfocusedPlaceholderColor = palette.muted,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ListView(
    element: ElementNode,
    spec: Spec,
    scope: Jv,
    onPress: (List<ActionCall>, Jv) -> Unit,
    onChange: (List<ActionCall>, Jv, String) -> Unit,
    seen: Set<String>,
) {
    val horizontal = prop(element, "direction", scope).str() == "horizontal"
    val rows = resolveValue(element.props.v["data"] ?: Jv.Nil, scope).arr().orEmpty()
    val template = element.children.firstOrNull() ?: return
    if (horizontal) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            rows.forEach { row ->
                Column(Modifier.width(144.dp)) {
                    Node(spec, template, row, onPress, onChange, seen)
                }
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
            rows.forEach { row ->
                Node(spec, template, row, onPress, onChange, seen)
            }
        }
    }
}
