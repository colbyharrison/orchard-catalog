package dev.catalog.orchard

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
    is Int -> Jv.Num(value.toDouble())
    is Long -> Jv.Num(value.toDouble())
    is Double -> Jv.Num(value)
    else -> Jv.Str(value.toString())
}

fun Jv.obj(): Map<String, Jv>? = (this as? Jv.Obj)?.v
fun Jv.arr(): List<Jv>? = (this as? Jv.Arr)?.v
fun Jv.str(): String? = (this as? Jv.Str)?.v
fun Jv.bool(): Boolean? = (this as? Jv.Bool)?.v
fun Jv.num(): Double? = (this as? Jv.Num)?.v

fun Jv.text(): String = when (this) {
    is Jv.Str -> v
    is Jv.Num -> if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()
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

fun Jv.pretty(): String = renderJson(0)

private fun Jv.renderJson(level: Int): String = when (this) {
    Jv.Nil -> "null"
    is Jv.Str -> jsonString(v)
    is Jv.Bool -> v.toString()
    is Jv.Num -> if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
    is Jv.Arr -> if (v.isEmpty()) "[]" else {
        val pad = "  ".repeat(level + 1)
        val end = "  ".repeat(level)
        v.joinToString(prefix = "[\n", postfix = "\n$end]", separator = ",\n") { pad + it.renderJson(level + 1) }
    }
    is Jv.Obj -> if (v.isEmpty()) "{}" else {
        val pad = "  ".repeat(level + 1)
        val end = "  ".repeat(level)
        v.entries.joinToString(prefix = "{\n", postfix = "\n$end}", separator = ",\n") { (key, value) ->
            "$pad${jsonString(key)}: ${value.renderJson(level + 1)}"
        }
    }
}

private fun jsonString(value: String) = buildString {
    append('"')
    for (ch in value) {
        when (ch) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> append(ch)
        }
    }
    append('"')
}
