package dev.catalog.orchard

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class LogLine(val id: Int, val kind: String, val title: String, val detail: String, val ok: Boolean)

data class Frame(val id: Int, val page: String, val spec: Spec, val state: Jv.Obj)

data class Finished(val request: PageRequest, val body: String, val ok: Boolean, val catalog: Int?)

class StageViewModel(app: Application) : AndroidViewModel(app) {
    val scenarios = demoScenarios

    var scenarioId by mutableStateOf(scenarios.first().id)
        private set
    var frames by mutableStateOf<List<Frame>>(emptyList())
        private set
    var failArmed by mutableStateOf(false)
    var inflight by mutableStateOf<PageRequest?>(null)
        private set
    var finished by mutableStateOf<Finished?>(null)
        private set
    val log = mutableStateListOf<LogLine>()

    private val server = CatalogServer { path ->
        getApplication<Application>().assets.open(path).bufferedReader().use { it.readText() }
    }
    private val tokens = mutableMapOf<String, Int>()
    private var logId = 1
    private var frameSeq = 1
    private var session = 0
    private var requestSeq = 0

    init {
        viewModelScope.launch { load(session) }
    }

    fun show(id: String) {
        if (id == scenarioId || scenarios.none { it.id == id }) return
        session += 1
        requestSeq += 1
        scenarioId = id
        frames = emptyList()
        log.clear()
        tokens.clear()
        inflight = null
        finished = null
        val generation = session
        viewModelScope.launch { load(generation) }
    }

    fun reset() {
        session += 1
        requestSeq += 1
        frames = emptyList()
        log.clear()
        tokens.clear()
        inflight = null
        finished = null
        val generation = session
        viewModelScope.launch { load(generation) }
    }

    fun press(frameId: Int, calls: List<ActionCall>, scope: Jv) {
        val generation = session
        viewModelScope.launch { run(frameId, generation, calls, scope) }
    }

    fun change(frameId: Int, calls: List<ActionCall>, scope: Jv, input: String) {
        val generation = session
        viewModelScope.launch { run(frameId, generation, calls.map { it.withInput(input) }, scope) }
    }

    private suspend fun load(generation: Int) {
        val demo = current()
        frameSeq = 1
        val response = ask(PageRequest(CLIENT_CATALOG, demo.start), generation) ?: return
        val state = response.state ?: return
        if (generation != session) return
        frames = listOf(Frame(1, demo.start, response.spec, state))
    }

    private suspend fun run(frameId: Int, generation: Int, calls: List<ActionCall>, scope: Jv) {
        for (call in calls) {
            if (generation != session) return
            val known = dispatch(frameId, generation, call.action, resolveParams(call.params, scope))
            if (!known) {
                push("local", call.action, "not in this catalog", false)
                return
            }
        }
    }

    private suspend fun dispatch(frameId: Int, generation: Int, action: String, params: Map<String, Jv>): Boolean {
        when (action) {
            "setState" -> setState(frameId, generation, params)
            "navigate" -> navigate(generation, params)
            "back" -> back(generation)
            "setTab" -> setTab(frameId, generation, params)
            "sendNote" -> sendNote(frameId, generation)
            "gateName" -> gateName(frameId, generation)
            "placeAndOpen" -> placeAndOpen(frameId, generation)
            "selectFruit" -> selectFruit(frameId, generation, params)
            "likeItem" -> likeItem(frameId, generation, params)
            "saveItem" -> saveItem(frameId, generation, params)
            "changeQty" -> changeQty(frameId, generation, params)
            "placeOrder" -> placeOrder(frameId, generation)
            else -> return false
        }
        return true
    }

    private suspend fun ask(request: PageRequest, generation: Int): PageResponse? {
        val ticket = ++requestSeq
        val fail = consumeFailure()
        inflight = request
        try {
            val response = server.request(request, fail)
            if (ticket != requestSeq || generation != session) return null
            inflight = null
            finished = Finished(request, response.toJv().pretty(), true, response.spec.catalogVersion)
            val kept = if (response.state == null) " · state kept" else ""
            push("backend", "server.request", "${request.page} · spec catalog ${response.spec.catalogVersion}$kept", true)
            return response
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (ticket != requestSeq || generation != session) return null
            val message = e.message ?: "rejected"
            inflight = null
            finished = Finished(request, Jv.Obj(mapOf("error" to Jv.Str(message))).pretty(), false, null)
            push("backend", "server.request", "${request.page} · $message", false)
            return null
        }
    }

    private fun current() = scenarios.first { it.id == scenarioId }

    private fun read(frameId: Int): Jv.Obj {
        val stack = frames
        val frame = if (current().flow) stack.lastOrNull() else stack.find { it.id == frameId }
        return frame?.state ?: Jv.Obj(emptyMap())
    }

    private fun write(frameId: Int, generation: Int, transform: (Jv.Obj) -> Jv.Obj) {
        if (generation != session) return
        val stack = frames
        val flow = current().flow
        val source = if (flow) stack.lastOrNull() else stack.find { it.id == frameId }
        if (source == null) return
        val next = transform(source.state)
        frames = if (flow) {
            stack.map { it.copy(state = next) }
        } else {
            stack.map { if (it.id == frameId) it.copy(state = next) else it }
        }
    }

    private suspend fun navigate(generation: Int, params: Map<String, Jv>) {
        if (generation != session) return
        val page = params["screen"]?.str()
        if (page.isNullOrEmpty()) {
            push("local", "navigate", "missing page", false)
            return
        }
        val flow = current().flow
        val args = params.filterKeys { it != "screen" }
        val request = PageRequest(
            catalog = CLIENT_CATALOG,
            page = page,
            args = if (!flow && args.isNotEmpty()) args else null,
            keepState = flow,
        )
        val response = ask(request, generation) ?: return
        if (generation != session) return
        val stack = frames
        val state = if (flow) stack.lastOrNull()?.state ?: Jv.Obj(emptyMap()) else response.state ?: Jv.Obj(emptyMap())
        val frame = Frame(++frameSeq, page, response.spec, state)
        frames = if (flow) stack.map { it.copy(state = state) } + frame else stack + frame
        push("local", "navigate", page, true)
    }

    private fun back(generation: Int) {
        if (generation != session) return
        requestSeq += 1
        inflight = null
        if (frames.size <= 1) {
            push("local", "back", "already at the root", false)
            return
        }
        frames = frames.dropLast(1)
        push("local", "back", "${frames.last().page} · no request", true)
    }

    private fun setState(frameId: Int, generation: Int, params: Map<String, Jv>) {
        if (generation != session) return
        val path = params["path"]?.str() ?: ""
        write(frameId, generation) { it.writePath(path, params["value"] ?: Jv.Nil) }
        push("local", "setState", path.ifEmpty { "missing path" }, true)
    }

    private fun setTab(frameId: Int, generation: Int, params: Map<String, Jv>) {
        if (generation != session) return
        val tab = if (params["tab"]?.str() == "held") "held" else "season"
        write(frameId, generation) {
            it.writePath("/tab", Jv.Str(tab))
                .writePath("/showSeason", Jv.Bool(tab == "season"))
                .writePath("/showHeld", Jv.Bool(tab == "held"))
        }
        push("local", "setTab", "$tab · not a route", true)
    }

    private suspend fun sendNote(frameId: Int, generation: Int) {
        if (generation != session) return
        val text = read(frameId).v["draft"]?.str()?.trim().orEmpty()
        if (text.isEmpty()) {
            write(frameId, generation) { it.writePath("/error", Jv.Str("Write a note first")) }
            push("local", "sendNote", "empty · no request", false)
            return
        }
        val token = nextToken("note")
        val fail = consumeFailure()
        write(frameId, generation) {
            it.writePath("/error", Jv.Str(""))
                .writePath("/canSend", Jv.Bool(false))
                .writePath("/sendLabel", Jv.Str("Sending"))
        }
        push("local", "sendNote", "shown immediately", true)
        try {
            mockBackend("sendNote", fail)
            if (!live("note", token) || generation != session) return
            write(frameId, generation) {
                it.writePath("/canSend", Jv.Bool(true))
                    .writePath("/sendLabel", Jv.Str("Send"))
                    .writePath("/draft", Jv.Str(""))
                    .writePath("/error", Jv.Str("The stall has it."))
            }
            push("backend", "sendNote", "confirmed", true)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (!live("note", token) || generation != session) return
            write(frameId, generation) {
                it.writePath("/canSend", Jv.Bool(true))
                    .writePath("/sendLabel", Jv.Str("Send"))
                    .writePath("/error", Jv.Str("Didn't go through. The note stayed."))
            }
            push("backend", "sendNote", "rejected · draft kept", false)
        }
    }

    private suspend fun gateName(frameId: Int, generation: Int) {
        if (generation != session) return
        val name = read(frameId).v["name"]?.str()?.trim().orEmpty()
        if (name.isEmpty()) {
            write(frameId, generation) { it.writePath("/error", Jv.Str("A name is required")) }
            push("local", "gateName", "stayed on this screen", false)
            return
        }
        write(frameId, generation) { it.writePath("/error", Jv.Str("")) }
        push("local", "gateName", "name stays on the flow", true)
        navigate(generation, mapOf("screen" to Jv.Str("checkout-confirm")))
    }

    private suspend fun placeAndOpen(frameId: Int, generation: Int) {
        if (generation != session) return
        val token = nextToken("receipt")
        val fail = consumeFailure()
        val snapshot = read(frameId)
        write(frameId, generation) {
            it.writePath("/canSubmit", Jv.Bool(false))
                .writePath("/placeLabel", Jv.Str("Sending"))
                .writePath("/note", Jv.Str("Sending the slip"))
        }
        push("local", "placeAndOpen", "navigation waits on the mock", true)
        try {
            mockBackend("placeAndOpen", fail)
            if (!live("receipt", token) || generation != session) return
            write(frameId, generation) {
                it.writePath("/canSubmit", Jv.Bool(false))
                    .writePath("/placeLabel", Jv.Str("Sent"))
                    .writePath("/note", Jv.Str("The stall has the slip."))
            }
            push("backend", "placeAndOpen", "confirmed · opening receipt", true)
            navigate(generation, mapOf("screen" to Jv.Str("receipt")))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (!live("receipt", token) || generation != session) return
            write(frameId, generation) {
                it.writePath("/canSubmit", snapshot.v["canSubmit"] ?: Jv.Bool(true))
                    .writePath("/placeLabel", snapshot.v["placeLabel"] ?: Jv.Str("Place order"))
                    .writePath("/note", Jv.Str("Didn't go through. Still on this screen."))
            }
            push("backend", "placeAndOpen", "rejected · no navigation", false)
        }
    }

    private fun selectFruit(frameId: Int, generation: Int, params: Map<String, Jv>) {
        if (generation != session) return
        val id = params["id"]?.str() ?: ""
        write(frameId, generation) { state ->
            val fruits = state.v["fruits"]?.arr()
            var next = state
            if (fruits != null) {
                val updated = fruits.map { item ->
                    val row = item.obj() ?: return@map item
                    Jv.Obj(row + ("card" to Jv.Str(if (row["id"]?.str() == id) "selected" else "plain")))
                }
                next = next.writePath("/fruits", Jv.Arr(updated))
            }
            next.writePath("/selected", Jv.Obj(mapOf(
                "name" to (params["name"] ?: Jv.Nil),
                "image" to (params["image"] ?: Jv.Nil),
                "detail" to (params["detail"] ?: Jv.Nil),
                "price" to (params["price"] ?: Jv.Nil),
            )))
        }
        push("local", "selectFruit", "${params["name"]?.text() ?: id} · no request", true)
    }

    private fun likeItem(frameId: Int, generation: Int, params: Map<String, Jv>) {
        if (generation != session) return
        val id = params["id"]?.str() ?: return
        val name = params["name"]?.text() ?: id
        var now = false
        write(frameId, generation) { state ->
            val items = state.v["items"]?.arr() ?: return@write state
            val next = items.map { item ->
                val row = item.obj() ?: return@map item
                if (row["id"]?.str() != id) return@map item
                now = row["liked"]?.bool() != true
                Jv.Obj(row + mapOf(
                    "liked" to Jv.Bool(now),
                    "heart" to Jv.Str(if (now) "♥" else "♡"),
                    "heartStyle" to Jv.Str(if (now) "primary" else "quiet"),
                ))
            }
            state.writePath("/items", Jv.Arr(next))
        }
        push("local", "likeItem", "$name · ${if (now) "liked" else "not liked"} · no request", true)
    }

    private suspend fun saveItem(frameId: Int, generation: Int, params: Map<String, Jv>) {
        val id = params["id"]?.str() ?: return
        val name = params["name"]?.text() ?: id
        val wasSaved = params["saved"]?.bool() == true
        val token = nextToken(id)
        val fail = consumeFailure()
        patchItem(frameId, generation, id) {
            it["canSave"] = Jv.Bool(false)
            it["saveLabel"] = Jv.Str("Saving")
            it["note"] = Jv.Str(if (wasSaved) "Taking it off the list" else "Saving")
        }
        push("local", "saveItem", "$name · ${if (wasSaved) "unsave" else "save"} shown immediately", true)
        try {
            mockBackend("saveItem", fail)
            if (!live(id, token) || generation != session) return
            patchItem(frameId, generation, id) {
                it["saved"] = Jv.Bool(!wasSaved)
                it["canSave"] = Jv.Bool(true)
                it["saveLabel"] = Jv.Str(if (wasSaved) "Save" else "Saved")
                it["note"] = Jv.Str(if (wasSaved) "On the counter" else "Held for you")
            }
            push("backend", "saveItem", "$name · confirmed", true)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (!live(id, token) || generation != session) return
            patchItem(frameId, generation, id) {
                it["canSave"] = Jv.Bool(true)
                it["saveLabel"] = Jv.Str(if (wasSaved) "Saved" else "Save")
                it["note"] = Jv.Str("Didn't go through")
            }
            push("backend", "saveItem", "$name · rejected, rolled back", false)
        }
    }

    private fun changeQty(frameId: Int, generation: Int, params: Map<String, Jv>) {
        if (generation != session) return
        val id = params["id"]?.str() ?: return
        val name = params["name"]?.text() ?: id
        val delta = params["delta"]?.num() ?: 0.0
        write(frameId, generation) { state ->
            val lines = state.v["lines"]?.arr()
            if (lines == null) {
                state
            } else {
                var total = 0.0
                val nextLines = lines.map { item ->
                    val row = item.obj() ?: return@map item
                    val cents = row["cents"]?.num() ?: 0.0
                    var qty = row["qty"]?.num() ?: 1.0
                    if (row["id"]?.str() == id) qty = maxOf(1.0, qty + delta)
                    total += cents * qty
                    Jv.Obj(row + mapOf("qty" to Jv.Num(qty), "linePrice" to Jv.Str(money((cents * qty).toInt()))))
                }
                state.writePath("/lines", Jv.Arr(nextLines)).writePath("/totalLabel", Jv.Str(money(total.toInt())))
            }
        }
        val qty = read(frameId).v["lines"]?.arr().orEmpty().firstNotNullOfOrNull { item ->
            val row = item.obj() ?: return@firstNotNullOfOrNull null
            if (row["id"]?.str() == id) row["qty"]?.num()?.toInt() else null
        } ?: 0
        push("local", "changeQty", "$name · $qty · no request", true)
    }

    private suspend fun placeOrder(frameId: Int, generation: Int) {
        if (generation != session) return
        val token = nextToken("order")
        val fail = consumeFailure()
        val snapshot = read(frameId)
        write(frameId, generation) {
            it.writePath("/canSubmit", Jv.Bool(false))
                .writePath("/placeLabel", Jv.Str("Sending"))
                .writePath("/note", Jv.Str("Sending the slip"))
        }
        push("local", "placeOrder", "button waits only for this call", true)
        try {
            mockBackend("placeOrder", fail)
            if (!live("order", token) || generation != session) return
            write(frameId, generation) {
                it.writePath("/canSubmit", Jv.Bool(false))
                    .writePath("/placeLabel", Jv.Str("Sent"))
                    .writePath("/note", Jv.Str("The stall has the slip."))
            }
            push("backend", "placeOrder", "confirmed", true)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (!live("order", token) || generation != session) return
            write(frameId, generation) {
                it.writePath("/canSubmit", snapshot.v["canSubmit"] ?: Jv.Bool(true))
                    .writePath("/placeLabel", snapshot.v["placeLabel"] ?: Jv.Str("Place order"))
                    .writePath("/note", Jv.Str("Didn't go through. The quantities stayed."))
            }
            push("backend", "placeOrder", "rejected · quantities were never part of the request", false)
        }
    }

    private fun patchItem(frameId: Int, generation: Int, id: String, patch: (MutableMap<String, Jv>) -> Unit) {
        write(frameId, generation) { state ->
            val items = state.v["items"]?.arr()
            if (items == null) {
                state
            } else {
                val next = items.map { item ->
                    val row = item.obj() ?: return@map item
                    if (row["id"]?.str() != id) return@map item
                    val copy = row.toMutableMap()
                    patch(copy)
                    Jv.Obj(copy)
                }
                state.writePath("/items", Jv.Arr(next))
            }
        }
    }

    private fun consumeFailure(): Boolean {
        if (!failArmed) return false
        failArmed = false
        return true
    }

    private fun tokenKey(key: String) = "$scenarioId:$key"

    private fun nextToken(key: String): Int {
        val scoped = tokenKey(key)
        val value = (tokens[scoped] ?: 0) + 1
        tokens[scoped] = value
        return value
    }

    private fun live(key: String, token: Int) = tokens[tokenKey(key)] == token

    private suspend fun mockBackend(name: String, fail: Boolean) {
        delay(700)
        if (fail) error("$name was rejected")
    }

    private fun money(cents: Int) = "$" + "%.2f".format(Locale.US, cents / 100.0)

    private fun push(kind: String, title: String, detail: String, ok: Boolean) {
        log.add(0, LogLine(logId++, kind, title, detail, ok))
        while (log.size > 12) log.removeAt(log.lastIndex)
    }
}
