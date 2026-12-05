package dev.catalog.orchard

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
    val version = (root["catalogVersion"]?.num() ?: 0.0).toInt()
    val rootId = root["root"]?.str() ?: ""
    val elements = root["elements"]?.obj().orEmpty().mapValues { (_, value) ->
        parseElement(value)
    }
    return Spec(version, rootId, elements)
}

private fun parseElement(value: Jv): ElementNode {
    val obj = value.obj().orEmpty()
    val props = obj["props"] as? Jv.Obj ?: Jv.Obj(emptyMap())
    val children = obj["children"]?.arr().orEmpty().mapNotNull { it.str() }
    val press = obj["on"]?.obj()?.get("press")
    return ElementNode(
        type = obj["type"]?.str() ?: "",
        props = props,
        children = children,
        press = parsePress(press),
    )
}

private fun parsePress(value: Jv?): List<ActionCall> {
    if (value == null) return emptyList()
    val calls = value.arr() ?: listOf(value)
    return calls.mapNotNull { call ->
        val obj = call.obj() ?: return@mapNotNull null
        val name = obj["action"]?.str() ?: return@mapNotNull null
        val params = obj["params"] as? Jv.Obj ?: Jv.Obj(emptyMap())
        ActionCall(name, params)
    }
}

fun resolveValue(value: Jv, scope: Jv): Jv {
    val binding = value.obj()
    if (binding != null && binding.size == 1 && binding["$state"] is Jv.Str) {
        return scope.readPath((binding["$state"] as Jv.Str).v)
    }
    return value
}

fun resolveParams(params: Jv.Obj, scope: Jv): Map<String, Jv> =
    params.v.mapValues { (_, value) -> resolveValue(value, scope) }

fun prop(element: ElementNode, key: String, scope: Jv): Jv {
    val raw = element.props.v[key] ?: return Jv.Nil
    return resolveValue(raw, scope)
}
