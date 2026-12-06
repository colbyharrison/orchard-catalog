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
    "themes" to ("specs/themes.json" to "specs/themes.state.json"),
    "doors" to ("specs/doors.json" to "specs/doors.state.json"),
    "doors-room" to ("specs/doors-room.json" to "specs/doors-room.state.json"),
    "fruit-list" to ("specs/fruit-list.json" to "specs/fruit-list.state.json"),
    "fruit-detail" to ("specs/fruit-detail.json" to "specs/fruit-detail.state.json"),
    "counter" to ("specs/counter.json" to "specs/counter.state.json"),
    "note" to ("specs/note.json" to "specs/note.state.json"),
    "checkout-basket" to ("specs/checkout-basket.json" to "specs/checkout-basket.state.json"),
    "checkout-details" to ("specs/checkout-details.json" to "specs/checkout-details.state.json"),
    "checkout-confirm" to ("specs/checkout-confirm.json" to "specs/checkout-confirm.state.json"),
    "inflight" to ("specs/inflight.json" to "specs/inflight.state.json"),
    "inflight-aside" to ("specs/inflight-aside.json" to "specs/inflight-aside.state.json"),
    "unknown" to ("specs/unknown.json" to "specs/unknown.state.json"),
    "teams" to ("specs/teams.json" to "specs/teams.state.json"),
    "receipt-confirm" to ("specs/receipt-confirm.json" to "specs/receipt-confirm.state.json"),
    "receipt" to ("specs/receipt.json" to "specs/receipt.state.json"),
    "popular" to ("specs/popular.json" to "specs/popular.state.json"),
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
        val assets = assetPages[id] ?: return null
        val spec = parseSpec(readAsset(assets.first))
        val state = parseJson(readAsset(assets.second)) as? Jv.Obj ?: Jv.Obj(emptyMap())
        return PageRecord(spec, state)
    }
}
