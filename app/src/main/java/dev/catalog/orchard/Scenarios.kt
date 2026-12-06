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
    Scenario("popular", "Basics", "Carousel", "Popular", "A heart sits on the photo. The rest of the card opens the detail page. Liking stays on the device.", false, "popular"),
)
