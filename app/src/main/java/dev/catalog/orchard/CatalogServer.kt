package dev.catalog.orchard

import kotlinx.coroutines.delay

const val CLIENT_CATALOG = 4
const val PAGE_DELAY_MS = 450L

data class PageRequest(
    val catalog: Int,
    val page: String,
    val args: Map<String, Jv>? = null,
    val keepState: Boolean = false,
)

data class PageResponse(
    val page: String,
    val spec: Spec,
    val state: Jv.Obj?,
)

data class PageRecord(val spec: Spec, val state: Jv.Obj)

fun PageRequest.toJv(): Jv.Obj = Jv.Obj(buildMap {
    put("catalog", Jv.Num(catalog.toDouble()))
    put("page", Jv.Str(page))
    if (!args.isNullOrEmpty()) put("args", Jv.Obj(args))
    if (keepState) put("keepState", Jv.Bool(true))
})

fun PageResponse.toJv(): Jv.Obj = Jv.Obj(
    mapOf(
        "page" to Jv.Str(page),
        "spec" to spec.toJv(),
        "state" to (state ?: Jv.Nil),
    ),
)

private val assetPages = mapOf(
    "stand" to ("specs/stand.json" to "specs/stand.state.json"),
    "saves" to ("specs/saves.json" to "specs/saves.state.json"),
    "order" to ("specs/order.json" to "specs/order.state.json"),
    "hold" to ("specs/hold.json" to "specs/hold.state.json"),
)

class CatalogServer(private val readAsset: (String) -> String) {
    suspend fun request(input: PageRequest, fail: Boolean = false): PageResponse {
        delay(PAGE_DELAY_MS)
        if (fail) error("rejected")
        if (input.page.isEmpty()) error("page must be an id")
        val found = read(input.page) ?: error("no page ${input.page}")
        if (found.spec.catalogVersion > input.catalog) {
            error("${input.page} needs catalog ${found.spec.catalogVersion}")
        }
        if (input.keepState) return PageResponse(input.page, found.spec, null)
        var state = found.state
        for ((key, value) in input.args.orEmpty()) {
            if (state.v.containsKey(key)) state = Jv.Obj(state.v + (key to value))
        }
        return PageResponse(input.page, found.spec, state)
    }

    private fun read(id: String): PageRecord? {
        val assets = assetPages[id]
        if (assets != null) {
            val spec = parseSpec(readAsset(assets.first))
            val state = parseJson(readAsset(assets.second)) as? Jv.Obj ?: Jv.Obj(emptyMap())
            return PageRecord(spec, state)
        }
        return scalePage(id)
    }
}
