package dev.catalog.orchard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

object OrchardTheme {
    val bg = Color(0xFFF3ECDF)
    val surface = Color(0xFFFFFAF3)
    val ink = Color(0xFF241C16)
    val muted = Color(0xFF7A6D60)
    val line = Color(0xFFE4D8C8)
    val accent = Color(0xFFD4532B)
    val accentInk = Color(0xFFFFFAF3)
    val accentSoft = Color(0xFFFFE8DF)
    val leaf = Color(0xFF355E45)
    val leafSoft = Color(0xFFE5EFE8)
    val title = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.SemiBold, lineHeight = 36.sp)
    val body = TextStyle(fontSize = 16.sp, lineHeight = 22.sp)
    val caption = TextStyle(fontSize = 14.sp, lineHeight = 18.sp)
    val price = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium)
}

@Composable
fun OrchardApp(model: StageViewModel = viewModel()) {
    val scenario = model.scenarios.first { it.id == model.scenarioId }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OrchardTheme.bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Catalog 3", color = OrchardTheme.leaf, style = OrchardTheme.caption)
        Text("Orchard", color = OrchardTheme.ink, style = OrchardTheme.title)
        Text(
            "Same specs as the preview. The phone below is Jetpack Compose. The log is the host.",
            color = OrchardTheme.muted,
            style = OrchardTheme.body,
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            model.scenarios.forEach { item ->
                val selected = item.id == model.scenarioId
                Button(
                    onClick = { model.show(item.id) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selected) OrchardTheme.ink else OrchardTheme.surface,
                        contentColor = if (selected) OrchardTheme.surface else OrchardTheme.ink,
                    ),
                ) {
                    Column {
                        Text(item.kicker, color = if (selected) OrchardTheme.line else OrchardTheme.muted, style = OrchardTheme.caption)
                        Text(item.title)
                    }
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, OrchardTheme.line, RoundedCornerShape(20.dp))
                .background(OrchardTheme.surface, RoundedCornerShape(20.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(scenario.summary, color = OrchardTheme.muted, style = OrchardTheme.body, modifier = Modifier.weight(1f))
                TextButton(onClick = { model.reset() }) { Text("Reset", color = OrchardTheme.leaf) }
            }
            CatalogRenderer(spec = model.spec, scope = model.state, onPress = model::press)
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
                Text("Taps land here. Local lines finish at once. Backend lines wait on the mock.", color = OrchardTheme.muted, style = OrchardTheme.body)
            } else {
                model.log.forEach { entry ->
                    val color = when {
                        entry.kind == "backend" && entry.ok -> OrchardTheme.leaf
                        entry.kind == "backend" -> OrchardTheme.accent
                        else -> OrchardTheme.ink
                    }
                    Text("${if (entry.kind == "backend") "Backend" else "Local"} · ${entry.title}", color = color, style = OrchardTheme.body)
                    Text(entry.detail, color = OrchardTheme.muted, style = OrchardTheme.caption)
                }
            }
        }
    }
}
