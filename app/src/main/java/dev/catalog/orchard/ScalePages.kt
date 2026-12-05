package dev.catalog.orchard

data class Scenario(
    val id: String,
    val group: String,
    val kicker: String,
    val title: String,
    val summary: String,
    val flow: Boolean,
    val start: String,
)

private fun s(value: String) = Jv.Str(value)
private fun n(value: Double) = Jv.Num(value)
private fun b(value: Boolean) = Jv.Bool(value)
private fun bind(path: String) = Jv.Obj(mapOf("\$state" to s(path)))
private fun input() = Jv.Obj(mapOf("\$input" to b(true)))

private fun el(
    type: String,
    props: Map<String, Jv> = emptyMap(),
    children: List<String> = emptyList(),
    press: List<ActionCall> = emptyList(),
    change: List<ActionCall> = emptyList(),
) = ElementNode(type, Jv.Obj(props), children, press, change)

private fun text(value: Jv, style: String = "body", extra: Map<String, Jv> = emptyMap()) =
    el("Text", mapOf("text" to value, "style" to s(style)) + extra)

private fun button(
    label: Jv,
    action: String,
    params: Map<String, Jv> = emptyMap(),
    style: String = "primary",
    enabled: Jv? = null,
) = el(
    "Button",
    buildMap {
        put("label", label)
        put("style", s(style))
        if (enabled != null) put("enabled", enabled)
    },
    press = listOf(ActionCall(action, Jv.Obj(params))),
)

private fun image(src: Jv, frame: String) = el("Image", mapOf("image" to src, "frame" to s(frame)))

private fun field(path: String, placeholder: String) = el(
    "Field",
    mapOf("value" to bind(path), "placeholder" to s(placeholder)),
    change = listOf(ActionCall("setState", Jv.Obj(mapOf("path" to s(path), "value" to input())))),
)

private fun listEl(direction: String, data: Jv, child: String) =
    el("List", mapOf("direction" to s(direction), "data" to data), listOf(child))

private fun col(gap: String = "md") = mapOf("direction" to s("vertical"), "gap" to s(gap))
private fun row(gap: String = "sm") = mapOf(
    "direction" to s("horizontal"),
    "gap" to s(gap),
    "align" to s("center"),
)

private fun stack(children: List<String>, props: Map<String, Jv> = col(), press: List<ActionCall> = emptyList()) =
    el("Stack", props, children, press)

private fun spec(elements: Map<String, ElementNode>) = Spec(4, "screen", elements)

private val backButton = button(s("Back"), "back", style = "quiet")

private fun basketLines() = Jv.Arr(listOf(
    Jv.Obj(mapOf("id" to s("persimmon"), "name" to s("Persimmon"), "qty" to n(2.0), "cents" to n(300.0), "linePrice" to s("\$6.00"))),
    Jv.Obj(mapOf("id" to s("pear"), "name" to s("Bosc pear"), "qty" to n(1.0), "cents" to n(250.0), "linePrice" to s("\$2.50"))),
))

private fun flowState() = Jv.Obj(mapOf(
    "lines" to basketLines(),
    "totalLabel" to s("\$8.50"),
    "name" to s(""),
    "error" to s(""),
    "note" to s(""),
    "placeLabel" to s("Place order"),
    "canSubmit" to b(true),
))

private fun qtyLine(): Map<String, ElementNode> = mapOf(
    "line" to stack(listOf("lineName", "qty", "linePrice"), row()),
    "lineName" to text(bind("/name"), extra = mapOf("grow" to b(true))),
    "qty" to stack(listOf("minus", "qtyLabel", "plus"), row()),
    "minus" to button(s("–"), "changeQty", mapOf("id" to bind("/id"), "name" to bind("/name"), "delta" to n(-1.0)), style = "quiet"),
    "qtyLabel" to text(bind("/qty")),
    "plus" to button(s("+"), "changeQty", mapOf("id" to bind("/id"), "name" to bind("/name"), "delta" to n(1.0)), style = "quiet"),
    "linePrice" to text(bind("/linePrice"), "price"),
)

private val themesSpec = spec(mapOf(
    "screen" to stack(listOf("kicker", "name", "photo", "themes"), col() + ("theme" to bind("/theme"))),
    "kicker" to text(s("Same spec"), "caption"),
    "name" to text(bind("/name"), "title"),
    "photo" to image(s("persimmon"), "hero"),
    "themes" to stack(listOf("paper", "night", "leaf"), row()),
    "paper" to button(s("Paper"), "setState", mapOf("path" to s("/theme"), "value" to s("paper")), style = "quiet"),
    "night" to button(s("Night"), "setState", mapOf("path" to s("/theme"), "value" to s("night")), style = "quiet"),
    "leaf" to button(s("Leaf"), "setState", mapOf("path" to s("/theme"), "value" to s("leaf")), style = "quiet"),
))

private val doorsSpec = spec(mapOf(
    "screen" to stack(listOf("kicker", "title", "produce", "checkout")),
    "kicker" to text(s("Where to"), "caption"),
    "title" to text(s("The market"), "title"),
    "produce" to button(s("Produce"), "navigate", mapOf("screen" to s("doors-room"), "name" to s("Produce"))),
    "checkout" to button(s("Checkout"), "navigate", mapOf("screen" to s("doors-room"), "name" to s("Checkout")), style = "quiet"),
))

private val doorsRoomSpec = spec(mapOf(
    "screen" to stack(listOf("kicker", "title", "body", "back")),
    "kicker" to text(s("Department"), "caption"),
    "title" to text(bind("/name"), "title"),
    "body" to text(s("This screen did not contain the menu. It only received a name.")),
    "back" to backButton,
))

private val fruitListSpec = spec(mapOf(
    "screen" to stack(listOf("title", "list")),
    "title" to text(s("On the table"), "title"),
    "list" to listEl("vertical", bind("/fruits"), "row"),
    "row" to el(
        "Stack",
        row(),
        listOf("thumb", "copy"),
        press = listOf(ActionCall("navigate", Jv.Obj(mapOf(
            "screen" to s("fruit-detail"),
            "name" to bind("/name"),
            "image" to bind("/image"),
            "detail" to bind("/detail"),
            "price" to bind("/price"),
        )))),
    ),
    "thumb" to image(bind("/image"), "thumb"),
    "copy" to stack(listOf("rowName", "rowPrice"), col("sm") + ("grow" to b(true))),
    "rowName" to text(bind("/name")),
    "rowPrice" to text(bind("/price"), "price"),
))

private val fruitDetailSpec = spec(mapOf(
    "screen" to stack(listOf("photo", "name", "price", "blurb", "back")),
    "photo" to image(bind("/image"), "hero"),
    "name" to text(bind("/name"), "title"),
    "price" to text(bind("/price"), "price"),
    "blurb" to text(bind("/detail")),
    "back" to backButton,
))

private val counterSpec = spec(mapOf(
    "screen" to stack(listOf("title", "switcher", "season", "held")),
    "title" to text(s("The counter"), "title"),
    "switcher" to stack(listOf("seasonTab", "heldTab"), row()),
    "seasonTab" to button(s("In season"), "setTab", mapOf("tab" to s("season")), style = "quiet"),
    "heldTab" to button(s("Held"), "setTab", mapOf("tab" to s("held")), style = "quiet"),
    "season" to stack(listOf("seasonCopy"), col("sm") + ("visible" to bind("/showSeason"))),
    "seasonCopy" to text(s("Persimmons, figs, and pears. Still on the table.")),
    "held" to stack(listOf("heldCopy"), col("sm") + ("visible" to bind("/showHeld"))),
    "heldCopy" to text(s("Nothing is held yet. This pile is the other local flag.")),
))

private val noteSpec = spec(mapOf(
    "screen" to stack(listOf("title", "field", "error", "send")),
    "title" to text(s("Leave a note"), "title"),
    "field" to field("/draft", "For the stall"),
    "error" to text(bind("/error"), "caption"),
    "send" to button(bind("/sendLabel"), "sendNote", enabled = bind("/canSend")),
))

private val checkoutBasketSpec = spec(buildMap {
    put("screen", stack(listOf("title", "lines", "total", "next")))
    put("title", text(s("Basket"), "title"))
    put("lines", listEl("vertical", bind("/lines"), "line"))
    putAll(qtyLine())
    put("total", text(bind("/totalLabel"), "title"))
    put("next", button(s("Add a name"), "navigate", mapOf("screen" to s("checkout-details"))))
})

private val checkoutDetailsSpec = spec(mapOf(
    "screen" to stack(listOf("title", "field", "error", "next", "back")),
    "title" to text(s("Who is this for"), "title"),
    "field" to field("/name", "Name"),
    "error" to text(bind("/error"), "caption"),
    "next" to button(s("Review"), "gateName"),
    "back" to backButton,
))

private val checkoutConfirmSpec = spec(mapOf(
    "screen" to stack(listOf("title", "who", "total", "back")),
    "title" to text(s("Review"), "title"),
    "who" to text(bind("/name")),
    "total" to text(bind("/totalLabel"), "title"),
    "back" to backButton,
))

private val inflightSpec = spec(mapOf(
    "screen" to stack(listOf("title", "list", "look")),
    "title" to text(s("One fig"), "title"),
    "list" to listEl("vertical", bind("/items"), "row"),
    "row" to stack(listOf("thumb", "copy", "save"), row()),
    "thumb" to image(bind("/image"), "thumb"),
    "copy" to stack(listOf("name", "note"), col("sm") + ("grow" to b(true))),
    "name" to text(bind("/name")),
    "note" to text(bind("/note"), "caption"),
    "save" to button(
        bind("/saveLabel"),
        "saveItem",
        mapOf("id" to bind("/id"), "name" to bind("/name"), "saved" to bind("/saved")),
        style = "quiet",
        enabled = bind("/canSave"),
    ),
    "look" to button(s("Look away"), "navigate", mapOf("screen" to s("inflight-aside"))),
))

private val inflightAsideSpec = spec(mapOf(
    "screen" to stack(listOf("title", "body", "back")),
    "title" to text(s("Looking away"), "title"),
    "body" to text(s("The save is still on the screen underneath. Back will show whatever the mock decided.")),
    "back" to backButton,
))

private val unknownSpec = spec(mapOf(
    "screen" to stack(listOf("title", "badge", "body", "share")),
    "title" to text(s("Still a screen"), "title"),
    "badge" to el("Badge", mapOf("text" to s("New"))),
    "body" to text(s("If a newer spec arrives, this client leaves a hole instead of crashing.")),
    "share" to button(s("Share"), "shareSheet", style = "quiet"),
))

private val teamsSpec = spec(mapOf(
    "screen" to stack(listOf("produce", "promo")),
    "produce" to stack(listOf("produceKicker", "produceName"), col("sm") + ("theme" to s("paper"))),
    "produceKicker" to text(s("Produce"), "caption"),
    "produceName" to text(s("Black fig"), "title"),
    "promo" to stack(listOf("promoKicker", "promoLine", "promoButton", "promoNote"), col("sm") + ("theme" to s("night"))),
    "promoKicker" to text(s("Promo"), "caption"),
    "promoLine" to text(s("Tonight only, the fig is cut.")),
    "promoButton" to button(s("Remind me"), "setState", mapOf("path" to s("/note"), "value" to s("Reminder kept on the device."))),
    "promoNote" to text(bind("/note"), "caption"),
))

private val receiptConfirmSpec = spec(mapOf(
    "screen" to stack(listOf("title", "total", "note", "place")),
    "title" to text(s("Send the slip"), "title"),
    "total" to text(bind("/totalLabel"), "title"),
    "note" to text(bind("/note"), "caption"),
    "place" to button(bind("/placeLabel"), "placeAndOpen", enabled = bind("/canSubmit")),
))

private val receiptSpec = spec(mapOf(
    "screen" to stack(listOf("kicker", "title", "note", "back")),
    "kicker" to text(s("Receipt"), "caption"),
    "title" to text(s("Sent"), "title"),
    "note" to text(bind("/note")),
    "back" to backButton,
))

private fun page(spec: Spec, state: () -> Jv.Obj): () -> PageRecord = { PageRecord(spec, state()) }

private val factories: Map<String, () -> PageRecord> = mapOf(
    "themes" to page(themesSpec) { Jv.Obj(mapOf("theme" to s("paper"), "name" to s("Persimmon"))) },
    "doors" to page(doorsSpec) { Jv.Obj(emptyMap()) },
    "doors-room" to page(doorsRoomSpec) { Jv.Obj(mapOf("name" to s(""))) },
    "fruit-list" to page(fruitListSpec) {
        Jv.Obj(mapOf("fruits" to Jv.Arr(listOf(
            Jv.Obj(mapOf("id" to s("fig"), "name" to s("Black fig"), "image" to s("fig"), "detail" to s("Split open, almost jam."), "price" to s("\$4.50"))),
            Jv.Obj(mapOf("id" to s("pear"), "name" to s("Bosc pear"), "image" to s("pear"), "detail" to s("Russet skin, crisp now."), "price" to s("\$2.50"))),
            Jv.Obj(mapOf("id" to s("apple"), "name" to s("Honeycrisp"), "image" to s("apple"), "detail" to s("Loud crunch."), "price" to s("\$2.00"))),
        ))))
    },
    "fruit-detail" to page(fruitDetailSpec) {
        Jv.Obj(mapOf("name" to s(""), "image" to s(""), "detail" to s(""), "price" to s("")))
    },
    "counter" to page(counterSpec) {
        Jv.Obj(mapOf("tab" to s("season"), "showSeason" to b(true), "showHeld" to b(false)))
    },
    "note" to page(noteSpec) {
        Jv.Obj(mapOf("draft" to s(""), "error" to s(""), "sendLabel" to s("Send"), "canSend" to b(true)))
    },
    "checkout-basket" to page(checkoutBasketSpec) { flowState() },
    "checkout-details" to page(checkoutDetailsSpec) { flowState() },
    "checkout-confirm" to page(checkoutConfirmSpec) { flowState() },
    "inflight" to page(inflightSpec) {
        Jv.Obj(mapOf("items" to Jv.Arr(listOf(Jv.Obj(mapOf(
            "id" to s("fig"),
            "name" to s("Black fig"),
            "image" to s("fig"),
            "saved" to b(false),
            "canSave" to b(true),
            "saveLabel" to s("Save"),
            "note" to s("On the counter"),
        ))))))
    },
    "inflight-aside" to page(inflightAsideSpec) { Jv.Obj(emptyMap()) },
    "unknown" to page(unknownSpec) { Jv.Obj(emptyMap()) },
    "teams" to page(teamsSpec) { Jv.Obj(mapOf("note" to s(""))) },
    "receipt-confirm" to page(receiptConfirmSpec) { flowState() },
    "receipt" to page(receiptSpec) { flowState() },
)

fun scalePage(id: String): PageRecord? = factories[id]?.invoke()

val demoScenarios = listOf(
    Scenario("stand", "Basics", "Local only", "Fruit stand", "Picking a fruit rewrites the detail on the device. Nothing is sent.", false, "stand"),
    Scenario("saves", "Basics", "Local, then a mutation", "Save a fruit", "The label flips immediately. The mocked backend confirms it, or the handler rolls it back.", false, "saves"),
    Scenario("order", "Basics", "Not every tap waits", "Order slip", "Quantities stay on the device. Place order is the only action that calls the backend.", false, "order"),
    Scenario("hold", "Basics", "Two names, no request", "Hold a fig", "One press runs two setState actions. There is no loading loop, because nothing is in flight.", false, "hold"),
    Scenario("themes", "Scale", "1 · Themes, not widgets", "Three stalls, one card", "A team ships a theme token. The button primitive does not change.", false, "themes"),
    Scenario("doors", "Scale", "2 · A stack of screens", "Department doors", "Navigate asks the mock for a page id. Back does not ask again.", false, "doors"),
    Scenario("detail", "Scale", "3 · Arguments", "Open a fruit", "The detail page has no list. The mock returns that spec, and the tapped row is copied onto its state.", false, "fruit-list"),
    Scenario("tabs", "Scale", "4 · Not every change is a route", "Two piles", "The handler stamps which pile is visible. The stack depth stays one.", false, "counter"),
    Scenario("note", "Scale", "5 · One new primitive", "A note to the stall", "Field is the only catalog addition. Empty input never starts a request. The handler writes the error.", false, "note"),
    Scenario("checkout", "Scale", "6 · One flow, many screens", "Basket, then a name", "Each step is a page request. Back does not ask again, and it does not rebuild the basket.", true, "checkout-basket"),
    Scenario("inflight", "Scale", "7 · A request outlives a screen", "Save, then look away", "Start a save, then open another page. The ticket stays on the list frame underneath.", false, "inflight"),
    Scenario("unknown", "Scale", "8 · Forward compatible", "A widget this build skips", "Badge is not in the catalog, and shareSheet is not a handler. The title and the note still render.", false, "unknown"),
    Scenario("teams", "Scale", "9 · Two teams, one screen", "Produce beside promo", "Each region names a theme. Neither team adds a primitive, and neither owns the screen.", false, "teams"),
    Scenario("receipt", "Scale", "10 · Navigate after the network", "Receipt, or stay", "The handler asks for the receipt page only after the mock accepts. Failure leaves you here.", true, "receipt-confirm"),
)
