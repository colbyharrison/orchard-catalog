package dev.catalog.orchard.skia

import java.io.File
import org.json.JSONArray
import org.json.JSONObject

sealed interface Jv {
    data class Str(val v: String) : Jv
    data class Num(val v: Double) : Jv
    data class Bool(val v: Boolean) : Jv
    data object Nil : Jv
    data class Arr(val v: List<Jv>) : Jv
    data class Obj(val v: Map<String, Jv>) : Jv
}

fun parseJson(raw: String): Jv = fromAny(JSONObject(raw))

private fun fromAny(value: Any?): Jv = when (value) {
    null, JSONObject.NULL -> Jv.Nil
    is JSONObject -> Jv.Obj(buildMap {
        val keys = value.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            put(key, fromAny(value.get(key)))
        }
    })
    is JSONArray -> Jv.Arr((0 until value.length()).map { fromAny(value.opt(it)) })
    is String -> Jv.Str(value)
    is Boolean -> Jv.Bool(value)
    is Number -> Jv.Num(value.toDouble())
    else -> Jv.Str(value.toString())
}

fun Jv.obj(): Map<String, Jv>? = (this as? Jv.Obj)?.v
fun Jv.str(): String? = (this as? Jv.Str)?.v
fun Jv.bool(): Boolean? = (this as? Jv.Bool)?.v

fun Jv.text(): String = when (this) {
    is Jv.Str -> v
    is Jv.Num -> if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
    is Jv.Bool -> v.toString()
    else -> ""
}

fun Jv.readPath(path: String): Jv {
    var current = this
    for (part in path.split('/').filter { it.isNotEmpty() }) {
        current = when (current) {
            is Jv.Obj -> current.v[part] ?: return Jv.Nil
            is Jv.Arr -> current.v.getOrNull(part.toIntOrNull() ?: return Jv.Nil) ?: return Jv.Nil
            else -> return Jv.Nil
        }
    }
    return current
}

fun Jv.Obj.writePath(path: String, value: Jv): Jv.Obj {
    val parts = path.split('/').filter { it.isNotEmpty() }
    if (parts.isEmpty()) return this
    fun write(node: Jv.Obj, index: Int): Jv.Obj {
        val key = parts[index]
        if (index == parts.lastIndex) return Jv.Obj(node.v + (key to value))
        val child = node.v[key] as? Jv.Obj ?: Jv.Obj(emptyMap())
        return Jv.Obj(node.v + (key to write(child, index + 1)))
    }
    return write(this, 0)
}

data class ActionCall(val action: String, val params: Jv.Obj)

data class ElementNode(
    val type: String,
    val props: Jv.Obj,
    val children: List<String>,
    val press: List<ActionCall>,
)

data class Spec(
    val catalogVersion: Int,
    val root: String,
    val elements: Map<String, ElementNode>,
)

fun parseSpec(raw: String): Spec {
    val root = parseJson(raw).obj() ?: emptyMap()
    val version = ((root["catalogVersion"] as? Jv.Num)?.v ?: 0.0).toInt()
    val rootId = root["root"]?.str() ?: ""
    val elements = root["elements"]?.obj().orEmpty().mapValues { (_, value) -> parseElement(value) }
    return Spec(version, rootId, elements)
}

private fun parseElement(value: Jv): ElementNode {
    val obj = value.obj().orEmpty()
    val props = obj["props"] as? Jv.Obj ?: Jv.Obj(emptyMap())
    val children = (obj["children"] as? Jv.Arr)?.v?.mapNotNull { it.str() }.orEmpty()
    val on = obj["on"]?.obj()
    return ElementNode(
        type = obj["type"]?.str() ?: "",
        props = props,
        children = children,
        press = parseCalls(on?.get("press")),
    )
}

private fun parseCalls(value: Jv?): List<ActionCall> {
    if (value == null) return emptyList()
    val calls = (value as? Jv.Arr)?.v ?: listOf(value)
    return calls.mapNotNull { call ->
        val obj = call.obj() ?: return@mapNotNull null
        val name = obj["action"]?.str() ?: return@mapNotNull null
        val params = obj["params"] as? Jv.Obj ?: Jv.Obj(emptyMap())
        ActionCall(name, params)
    }
}

fun resolveValue(value: Jv, scope: Jv): Jv {
    val binding = value.obj()
    if (binding != null && binding.size == 1 && binding["\$state"] is Jv.Str) {
        return scope.readPath((binding["\$state"] as Jv.Str).v)
    }
    return value
}

fun resolveParams(params: Jv.Obj, scope: Jv): Map<String, Jv> =
    params.v.mapValues { (_, value) -> resolveValue(value, scope) }

fun prop(element: ElementNode, key: String, scope: Jv): Jv {
    val raw = element.props.v[key] ?: return Jv.Nil
    return resolveValue(raw, scope)
}

fun shown(element: ElementNode, scope: Jv): Boolean {
    val raw = element.props.v["visible"] ?: return true
    return resolveValue(raw, scope).bool() ?: true
}

data class Step(val state: Jv.Obj, val skipped: List<String>)

fun reduce(state: Jv.Obj, calls: List<ActionCall>, scope: Jv): Step {
    var next = state
    val skipped = mutableListOf<String>()
    for (call in calls) {
        val params = resolveParams(call.params, scope)
        when (call.action) {
            "setState" -> {
                val path = params["path"]?.str()
                if (path.isNullOrEmpty()) skipped += "setState"
                else next = next.writePath(path, params["value"] ?: Jv.Nil)
            }
            "setTab" -> {
                val tab = if (params["tab"]?.str() == "held") "held" else "season"
                next = next
                    .writePath("/tab", Jv.Str(tab))
                    .writePath("/showSeason", Jv.Bool(tab == "season"))
                    .writePath("/showHeld", Jv.Bool(tab == "held"))
            }
            else -> skipped += call.action
        }
    }
    return Step(next, skipped)
}

data class LoadedPage(val name: String, val spec: Spec, val state: Jv.Obj)

fun repoRoot(start: File = File(System.getProperty("user.dir")).absoluteFile): File {
    var dir: File? = start
    while (dir != null) {
        if (File(dir, "app/src/main/assets/specs/counter.json").isFile) return dir
        dir = dir.parentFile
    }
    error("Could not find orchard-catalog specs from $start")
}

fun loadCatalogPage(root: File, page: String): LoadedPage {
    require(page.matches(Regex("[a-z0-9-]+"))) { "Unexpected page name: $page" }
    val dir = File(root, "app/src/main/assets/specs")
    val spec = parseSpec(File(dir, "$page.json").readText())
    val stateFile = File(dir, "$page.state.json")
    val state = if (stateFile.isFile) {
        parseJson(stateFile.readText()) as? Jv.Obj ?: Jv.Obj(emptyMap())
    } else {
        Jv.Obj(emptyMap())
    }
    return LoadedPage(page, spec, state)
}
