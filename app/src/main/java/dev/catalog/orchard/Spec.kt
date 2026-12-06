package dev.catalog.orchard

data class ActionCall(val action: String, val params: Jv.Obj)

data class ElementNode(
    val type: String,
    val props: Jv.Obj,
    val children: List<String>,
    val press: List<ActionCall>,
    val change: List<ActionCall> = emptyList(),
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
    val on = obj["on"]?.obj()
    return ElementNode(
        type = obj["type"]?.str() ?: "",
        props = props,
        children = children,
        press = parseCalls(on?.get("press")),
        change = parseCalls(on?.get("change")),
    )
}

private fun parseCalls(value: Jv?): List<ActionCall> {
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

fun isInput(value: Jv): Boolean {
    val binding = value.obj() ?: return false
    return binding.size == 1 && binding["\$input"] == Jv.Bool(true)
}

fun ActionCall.withInput(input: String) = ActionCall(
    action,
    Jv.Obj(params.v.mapValues { (_, value) -> if (isInput(value)) Jv.Str(input) else value }),
)

fun unknownTypes(spec: Spec): List<String> {
    val known = setOf("Stack", "Overlay", "Text", "Image", "Button", "List", "Field")
    return spec.elements.values.map { it.type }.filter { it !in known }.distinct()
}

fun Spec.toJv(): Jv.Obj = Jv.Obj(
    mapOf(
        "catalogVersion" to Jv.Num(catalogVersion.toDouble()),
        "root" to Jv.Str(root),
        "elements" to Jv.Obj(elements.mapValues { (_, node) -> node.toJv() }),
    ),
)

private fun ElementNode.toJv(): Jv.Obj = Jv.Obj(buildMap {
    put("type", Jv.Str(type))
    if (props.v.isNotEmpty()) put("props", props)
    if (children.isNotEmpty()) put("children", Jv.Arr(children.map { Jv.Str(it) }))
    if (press.isNotEmpty() || change.isNotEmpty()) {
        put("on", Jv.Obj(buildMap {
            if (press.isNotEmpty()) put("press", callsToJv(press))
            if (change.isNotEmpty()) put("change", callsToJv(change))
        }))
    }
})

private fun ActionCall.toJv(): Jv.Obj = Jv.Obj(buildMap {
    put("action", Jv.Str(action))
    if (params.v.isNotEmpty()) put("params", params)
})

private fun callsToJv(calls: List<ActionCall>): Jv =
    if (calls.size == 1) calls.first().toJv() else Jv.Arr(calls.map { it.toJv() })

