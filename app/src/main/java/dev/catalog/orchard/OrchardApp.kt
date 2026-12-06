package dev.catalog.orchard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

object OrchardTheme {
    val bg = PaperPalette.bg
    val surface = PaperPalette.surface
    val ink = PaperPalette.ink
    val muted = PaperPalette.muted
    val line = PaperPalette.line
    val accent = PaperPalette.accent
    val leaf = PaperPalette.leaf
    val title = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.SemiBold, lineHeight = 36.sp)
    val body = TextStyle(fontSize = 16.sp, lineHeight = 22.sp)
    val caption = TextStyle(fontSize = 14.sp, lineHeight = 18.sp)
    val price = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium)
}

@Composable
fun OrchardApp(model: StageViewModel = viewModel()) {
    val scenario = model.scenarios.first { it.id == model.scenarioId }
    val top = model.frames.lastOrNull()
    val skipped = top?.let { unknownTypes(it.spec) }.orEmpty()
    val request = model.inflight ?: model.finished?.request
    val pageId = model.inflight?.page ?: top?.page ?: scenario.start
    val scroll = rememberScrollState()
    var stageTop by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf(false) }
    LaunchedEffect(model.scenarioId) {
        if (picked) {
            // The next spec arrives after the tap. Wait until the page is tall enough to put that demo at the top.
            withTimeoutOrNull(700) {
                snapshotFlow { scroll.maxValue }.filter { stageTop == 0 || it >= stageTop }.first()
            }
            scroll.animateScrollTo(stageTop)
        }
        picked = true
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OrchardTheme.bg)
            .verticalScroll(scroll)
            .padding(horizontal = 20.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Catalog $CLIENT_CATALOG", color = OrchardTheme.leaf, style = OrchardTheme.caption)
        Text("Orchard", color = OrchardTheme.ink, style = OrchardTheme.title)
        Text(
            "Every demo is listed below. The line under the name is what that screen shows.",
            color = OrchardTheme.muted,
            style = OrchardTheme.body,
        )
        model.scenarios.groupBy { it.group }.forEach { (group, items) ->
            Text(group, color = OrchardTheme.ink, fontWeight = FontWeight.SemiBold, style = OrchardTheme.body)
            items.forEach { item ->
                DemoRow(item, selected = item.id == model.scenarioId, onOpen = { model.show(item.id) })
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    val parent = coords.parentLayoutCoordinates
                    stageTop = if (parent == null) 0 else parent.localPositionOf(coords, Offset.Zero).y.toInt()
                }
                .border(1.dp, OrchardTheme.line, RoundedCornerShape(20.dp))
                .background(OrchardTheme.surface, RoundedCornerShape(20.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(scenario.kicker, color = OrchardTheme.leaf, style = OrchardTheme.caption)
                    Text(scenario.title, color = OrchardTheme.ink, style = OrchardTheme.body, fontWeight = FontWeight.SemiBold)
                    Text(scenario.summary, color = OrchardTheme.muted, style = OrchardTheme.body)
                    Text(
                        "catalog $CLIENT_CATALOG · page $pageId",
                        color = OrchardTheme.ink,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                    )
                    if (skipped.isNotEmpty()) {
                        Text("Skipped primitive: ${skipped.joinToString(", ")}", color = OrchardTheme.accent, style = OrchardTheme.caption)
                    }
                    if (model.frames.isNotEmpty()) {
                        Text(model.frames.joinToString(" / ") { it.page }, color = OrchardTheme.muted, style = OrchardTheme.caption)
                    }
                }
                TextButton(onClick = { model.reset() }) { Text("Reset", color = OrchardTheme.leaf) }
            }
            if (top != null) {
                CatalogRenderer(
                    spec = top.spec,
                    scope = top.state,
                    onPress = { calls, scope -> model.press(top.id, calls, scope) },
                    onChange = { calls, scope, input -> model.change(top.id, calls, scope, input) },
                )
            } else {
                Text(
                    if (model.inflight == null && model.finished?.ok == false) "The server did not return a spec." else "Waiting for the spec.",
                    color = OrchardTheme.muted,
                    style = OrchardTheme.body,
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, OrchardTheme.line, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("server.request", color = OrchardTheme.ink, fontWeight = FontWeight.Medium)
            Text(
                "Arguments are copied only onto fields the page already has. keepState returns a spec and no state.",
                color = OrchardTheme.muted,
                style = OrchardTheme.caption,
            )
            if (request == null) {
                Text("Nothing has been asked yet.", color = OrchardTheme.muted, style = OrchardTheme.body)
            } else {
                Text("Request", color = OrchardTheme.muted, style = OrchardTheme.caption)
                Text(
                    request.toJv().pretty(),
                    color = OrchardTheme.ink,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
                val waiting = model.inflight != null
                val failed = !waiting && model.finished?.ok == false
                Text(
                    when {
                        waiting -> "Waiting"
                        failed -> "Error"
                        else -> "Response · spec catalog ${model.finished?.catalog ?: ""}"
                    },
                    color = if (failed) OrchardTheme.accent else OrchardTheme.leaf,
                    style = OrchardTheme.caption,
                )
                Text(
                    if (waiting) "…" else model.finished?.body.orEmpty(),
                    color = OrchardTheme.ink,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, OrchardTheme.line, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("What ran", color = OrchardTheme.ink, modifier = Modifier.weight(1f))
                Checkbox(checked = model.failArmed, onCheckedChange = { model.failArmed = it })
                Text("Fail next request", style = OrchardTheme.caption)
            }
            if (model.log.isEmpty()) {
                Text(
                    "A page load asks the server class. A quantity change does not. Back uses the spec already on the stack.",
                    color = OrchardTheme.muted,
                    style = OrchardTheme.body,
                )
            } else {
                model.log.forEach { entry ->
                    val color = when {
                        entry.kind == "backend" && entry.ok -> OrchardTheme.leaf
                        entry.kind == "backend" -> OrchardTheme.accent
                        else -> OrchardTheme.ink
                    }
                    Text("${if (entry.kind == "backend") "Server" else "Local"} · ${entry.title}", color = color, style = OrchardTheme.body)
                    Text(entry.detail, color = OrchardTheme.muted, style = OrchardTheme.caption)
                }
            }
        }
    }
}

@Composable
private fun DemoRow(item: Scenario, selected: Boolean, onOpen: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (selected) OrchardTheme.leaf else OrchardTheme.line, RoundedCornerShape(16.dp))
            .background(if (selected) PaperPalette.leafSoft else OrchardTheme.surface, RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .semantics { this.selected = selected }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(item.kicker, color = OrchardTheme.leaf, style = OrchardTheme.caption)
        Text(item.title, color = OrchardTheme.ink, style = OrchardTheme.body, fontWeight = FontWeight.SemiBold)
        Text(item.summary, color = OrchardTheme.muted, style = OrchardTheme.body)
    }
}
