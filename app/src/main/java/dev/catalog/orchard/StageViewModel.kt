package dev.catalog.orchard

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class ScenarioMeta(
    val id: String,
    val kicker: String,
    val title: String,
    val summary: String,
    val specAsset: String,
    val stateAsset: String,
)

data class LogLine(val id: Int, val kind: String, val title: String, val detail: String, val ok: Boolean)

class StageViewModel(app: Application) : AndroidViewModel(app) {
    val scenarios = listOf(
        ScenarioMeta("stand", "Local only", "Fruit stand", "Picking a fruit rewrites the detail on the device. Nothing is sent.", "specs/stand.json", "specs/stand.state.json"),
        ScenarioMeta("saves", "Local, then a mutation", "Save a fruit", "The label flips immediately. The mock confirms it, or the handler rolls it back.", "specs/saves.json", "specs/saves.state.json"),
        ScenarioMeta("order", "Not every tap waits", "Order slip", "Quantities stay on the device. Place order is the only call.", "specs/order.json", "specs/order.state.json"),
        ScenarioMeta("hold", "Two names, no request", "Hold a fig", "One press runs two setState actions. Nothing is in flight.", "specs/hold.json", "specs/hold.state.json"),
    )

    var scenarioId by mutableStateOf(scenarios.first().id)
        private set
    var spec by mutableStateOf(Spec(3, "", emptyMap()))
        private set
    var state by mutableStateOf(Jv.Obj(emptyMap()))
        private set
    var failArmed by mutableStateOf(false)
    val log = mutableStateListOf<LogLine>()

    private val tokens = mutableMapOf<String, Int>()
    private var logId = 1
    private var initialState = Jv.Obj(emptyMap())

    init {
        show(scenarioId)
    }

    fun show(id: String) {
        val scenario = scenarios.first { it.id == id }
        scenarioId = id
        spec = parseSpec(readAsset(scenario.specAsset))
        val parsed = parseJson(readAsset(scenario.stateAsset)) as? Jv.Obj ?: Jv.Obj(emptyMap())
        initialState = parsed
        state = parsed
        log.clear()
    }

    fun reset() {
        state = initialState
        log.clear()
    }

    fun press(calls: List<ActionCall>, scope: Jv) {
        viewModelScope.launch {
            for (call in calls) {
                val params = resolveParams(call.params, scope)
                val known = dispatch(call.action, params)
                if (!known) {
                    push("local", call.action, "not in this catalog", false)
                    return@launch
                }
            }
        }
    }

    private suspend fun dispatch(action: String, params: Map<String, Jv>): Boolean {
        when (action) {
            "setState" -> setState(params)
            "selectFruit" -> selectFruit(params)
            "saveItem" -> saveItem(params)
            "changeQty" -> changeQty(params)
            "placeOrder" -> placeOrder()
            else -> return false
        }
        return true
    }

    private fun setState(params: Map<String, Jv>) {
        val path = params["path"]?.str() ?: ""
        state = state.writePath(path, params["value"] ?: Jv.Nil)
        push("local", "setState", path.ifEmpty { "missing path" }, true)
    }

    private fun selectFruit(params: Map<String, Jv>) {
        val id = params["id"]?.str() ?: ""
        val fruits = state.v["fruits"]?.arr()
        val nextFruits = fruits?.map { item ->
            val row = item.obj() ?: return@map item
            Jv.Obj(row + ("card" to Jv.Str(if (row["id"]?.str() == id) "selected" else "plain")))
        }
        val selected = mapOf(
            "name" to (params["name"] ?: Jv.Nil),
            "image" to (params["image"] ?: Jv.Nil),
            "detail" to (params["detail"] ?: Jv.Nil),
            "price" to (params["price"] ?: Jv.Nil),
        )
        var next = state
        if (nextFruits != null) next = next.writePath("/fruits", Jv.Arr(nextFruits))
        next = next.writePath("/selected", Jv.Obj(selected))
        state = next
        push("local", "selectFruit", "${params["name"]?.text() ?: id} · no request", true)
    }

    private suspend fun saveItem(params: Map<String, Jv>) {
        val id = params["id"]?.str() ?: return
        val name = params["name"]?.text() ?: id
        val wasSaved = params["saved"]?.bool() == true
        val token = nextToken(id)
        val fail = consumeFailure()
        patchItem(id) {
            it["canSave"] = Jv.Bool(false)
            it["saveLabel"] = Jv.Str("Saving")
            it["note"] = Jv.Str(if (wasSaved) "Taking it off the list" else "Saving")
        }
        push("local", "saveItem", "$name · ${if (wasSaved) "unsave" else "save"} shown immediately", true)
        try {
            mockBackend("saveItem", fail)
            if (tokens[id] != token) return
            patchItem(id) {
                it["saved"] = Jv.Bool(!wasSaved)
                it["canSave"] = Jv.Bool(true)
                it["saveLabel"] = Jv.Str(if (wasSaved) "Save" else "Saved")
                it["note"] = Jv.Str(if (wasSaved) "On the counter" else "Held for you")
            }
            push("backend", "saveItem", "$name · confirmed", true)
        } catch (_: Exception) {
            if (tokens[id] != token) return
            patchItem(id) {
                it["canSave"] = Jv.Bool(true)
                it["saveLabel"] = Jv.Str(if (wasSaved) "Saved" else "Save")
                it["note"] = Jv.Str("Didn't go through")
            }
            push("backend", "saveItem", "$name · rejected, rolled back", false)
        }
    }

    private fun changeQty(params: Map<String, Jv>) {
        val id = params["id"]?.str() ?: return
        val name = params["name"]?.text() ?: id
        val delta = params["delta"]?.num() ?: 0.0
        val lines = state.v["lines"]?.arr() ?: return
        var total = 0.0
        var nextQty = 0
        val nextLines = lines.map { item ->
            val row = item.obj() ?: return@map item
            val cents = row["cents"]?.num() ?: 0.0
            var qty = row["qty"]?.num() ?: 1.0
            if (row["id"]?.str() == id) qty = maxOf(1.0, qty + delta)
            total += cents * qty
            if (row["id"]?.str() == id) nextQty = qty.toInt()
            Jv.Obj(row + mapOf("qty" to Jv.Num(qty), "linePrice" to Jv.Str(money((cents * qty).toInt()))))
        }
        state = state.writePath("/lines", Jv.Arr(nextLines)).writePath("/totalLabel", Jv.Str(money(total.toInt())))
        push("local", "changeQty", "$name · $nextQty · no request", true)
    }

    private suspend fun placeOrder() {
        val token = nextToken("order")
        val fail = consumeFailure()
        val snapshot = state
        state = state.writePath("/canSubmit", Jv.Bool(false))
            .writePath("/placeLabel", Jv.Str("Sending"))
            .writePath("/note", Jv.Str("Sending the slip"))
        push("local", "placeOrder", "button waits only for this call", true)
        try {
            mockBackend("placeOrder", fail)
            if (tokens["order"] != token) return
            state = state.writePath("/canSubmit", Jv.Bool(false))
                .writePath("/placeLabel", Jv.Str("Sent"))
                .writePath("/note", Jv.Str("The stall has the slip."))
            push("backend", "placeOrder", "confirmed", true)
        } catch (_: Exception) {
            if (tokens["order"] != token) return
            state = state.writePath("/canSubmit", snapshot.v["canSubmit"] ?: Jv.Bool(true))
                .writePath("/placeLabel", snapshot.v["placeLabel"] ?: Jv.Str("Place order"))
                .writePath("/note", Jv.Str("Didn't go through. The quantities stayed."))
            push("backend", "placeOrder", "rejected · quantities were never part of the request", false)
        }
    }

    private fun patchItem(id: String, patch: (MutableMap<String, Jv>) -> Unit) {
        val items = state.v["items"]?.arr() ?: return
        val next = items.map { item ->
            val row = item.obj() ?: return@map item
            if (row["id"]?.str() != id) return@map item
            val copy = row.toMutableMap()
            patch(copy)
            Jv.Obj(copy)
        }
        state = state.writePath("/items", Jv.Arr(next))
    }

    private fun consumeFailure(): Boolean {
        if (!failArmed) return false
        failArmed = false
        return true
    }

    private fun nextToken(key: String): Int {
        val value = (tokens[key] ?: 0) + 1
        tokens[key] = value
        return value
    }

    private suspend fun mockBackend(name: String, fail: Boolean) {
        delay(700)
        if (fail) error("$name was rejected")
    }

    private fun money(cents: Int) = "$" + "%.2f".format(cents / 100.0)

    private fun push(kind: String, title: String, detail: String, ok: Boolean) {
        log.add(0, LogLine(logId++, kind, title, detail, ok))
        while (log.size > 12) log.removeAt(log.lastIndex)
    }

    private fun readAsset(path: String): String =
        getApplication<Application>().assets.open(path).bufferedReader().use { it.readText() }
}
