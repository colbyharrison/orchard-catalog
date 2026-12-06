# Orchard

A native Android demo of a server-driven screen. Jetpack Compose draws JSON. It does not know what a fruit stand or a checkout flow is. Those are pages.

Open this folder in Android Studio and run `app` on a device or emulator. Catalog version is 4. minSdk 26. The first page names every example and the line under each name is what that screen shows. Tap one and that example opens on its own page: the spec, the `CatalogServer.request` that produced it, and a log of what ran. Examples returns to the list. `CatalogServer` is a class in the app, with a short delay. It is not an HTTP server.

Fruit photos are in `app/src/main/assets/fruits`.

## What a page is

Every example is a page id. The spec and its initial state are JSON in `app/src/main/assets/specs`. The first four files are catalog 3 and still render. The rest are catalog 4.

```json
{ "catalog": 4, "page": "stand" }
{ "catalog": 4, "page": "fruit-detail", "args": { "name": "Black fig" } }
{ "catalog": 4, "page": "checkout-details", "keepState": true }
```

`catalog` is the version this client speaks. A spec newer than that is refused. `args` are copied only onto keys the page's initial state already has. `keepState` returns the spec and `state: null`, so a multi-screen flow keeps the bag it already has.

Back does not ask again. Changing a quantity does not ask at all. "Fail next request" rejects the next page load or mutation.

| Example | Starts at | What it shows |
|---|---|---|
| Fruit stand | `stand` | Picking a fruit is local. Nothing is sent. |
| Save a fruit | `saves` | The label flips immediately. The mock confirms it, or the handler rolls it back. |
| Order slip | `order` | Quantities stay on the device. Place order is the only call. |
| Hold a fig | `hold` | One press runs two `setState` actions. Nothing is in flight. |
| Popular | `popular` | Each card has a heart on the photo. The rest of the card opens the detail page. Liking stays on the device. |
| Three stalls, one card | `themes` | A theme token. The button primitive does not change. |
| Department doors | `doors` | Navigate asks for a page. Back does not. |
| Open a fruit | `fruit-list` | The detail page has no list. The tapped row is copied on as `args`. |
| Two piles | `counter` | Which pile is visible is a flag. The stack depth stays one. |
| A note to the stall | `note` | `Field`. An empty note never starts a request. |
| Basket, then a name | `checkout-basket` | One flow across pages. `keepState`. |
| Save, then look away | `inflight` | The save stays on the screen underneath. |
| A widget this build skips | `unknown` | `Badge` is not in the catalog. The title still renders. |
| Produce beside promo | `teams` | Two theme regions. Neither team adds a primitive. |
| Receipt, or stay | `receipt-confirm` | The next page is requested only after the mock accepts. |

## Primitives

The renderer switches on `type`. These seven are the catalog. Any other type is skipped and named on screen. A press whose action this build does not handle is logged, and that press stops.

A prop is a literal or `{ "$state": "/path" }`. Inside a `List`, the path is read from that row. `{ "$input": true }` is the text just typed, and only means something on `on.change`.

`visible` may be set on any element. Omitted means shown. `false` hides that element and its children.

`grow` may be set on a child of a `Stack`. The parent gives that child the leftover space along the row or column. A `Text` with `grow` is one line and ellipsizes.

### Stack

A row or a column.

| Prop | Values |
|---|---|
| `direction` | `vertical` (default) or `horizontal` |
| `gap` | `sm`, `md` (default), `lg` |
| `align` | `center` centers a horizontal stack on the cross axis. Otherwise children sit at the top. |
| `theme` | `paper`, `night`, or `leaf`. Recolors this stack and everything inside it. |
| `style` | `plain` or `selected`. Draws a card. `selected` fills it. |
| `on.press` | When present, the whole stack is tappable. |

### Overlay

Children share one box. A child with no `place` is drawn in order and sets the size. A later child with `place` is drawn on top of that box. A press on the child on top does not press the child underneath.

| Prop | Values |
|---|---|
| `place` | On a child: `topStart`, `topEnd`, `bottomStart`, `bottomEnd`, or `center`. Omitted means the child stays in the back layer. |
| `on.press` | When present, the box behind the placed children is tappable. |

### Text

| Prop | Values |
|---|---|
| `text` | The string to draw. An empty string draws nothing. |
| `style` | `body` (default), `title`, `caption`, or `price`. |

### Image

| Prop | Values |
|---|---|
| `image` | A file name without the extension. `fig` loads `fruits/fig.jpg`. An empty key draws a blank block. |
| `frame` | `hero`, `thumb`, `card` (default), or `square`. `square` is as wide as the parent and equally tall. |

### Button

| Prop | Values |
|---|---|
| `label` | The string on the button. One or two characters (`+`, `–`) are drawn as a round icon button. |
| `style` | `primary` (default) or `quiet`. |
| `enabled` | Omitted means enabled. `false` disables it. A button with no `on.press` is also disabled. |
| `on.press` | The action to run. |

### List

One template, repeated once per row.

| Prop | Values |
|---|---|
| `direction` | `vertical`, or `horizontal` (scrolls). |
| `data` | An array. Each item is the state scope for the template. |
| `children` | One element id, the row. |

### Field

One line of text.

| Prop | Values |
|---|---|
| `value` | The current string. |
| `placeholder` | Shown while the value is empty. |
| `on.change` | Fired with the new string. |

`PRIMITIVES.md` is the plan for growing this set. It is not a list of what the app draws today.

## Actions this demo runs

The spec names an action. The host runs it. Loading is not a primitive. A page request leaves the current screen up until the next spec arrives. The first screen of an example, which has no spec yet, says it is waiting. A mutation writes its own wait into state (`Sending`, `canSend: false`) and the same `Button` draws it.

| Action | What it does |
|---|---|
| `setState` | Writes a path on the current screen. No request. |
| `navigate` | Asks for another page. In a flow, `keepState` is set and no args are sent. |
| `back` | Pops the frame. No request. |
| `setTab` | Stamps which pile is visible. Not a route. |
| `selectFruit` | Rewrites the selected card and the detail. No request. |
| `likeItem` | Flips the heart on that card. No request. |
| `changeQty` | Updates a line and the total. No request. |
| `saveItem` | Shows the new label immediately, then the mock confirms it or the handler rolls it back. |
| `sendNote` | An empty field never calls. Otherwise the label becomes Sending. |
| `gateName` | An empty name stays on this screen. A name navigates forward. |
| `placeOrder` | Sends the slip. The quantities were already local. |
| `placeAndOpen` | Opens the receipt only after the mock accepts. Failure leaves you here. |

## What to read

| File | Role |
|---|---|
| `CatalogRenderer.kt` | The switch on `type`. |
| `CatalogServer.kt` | `request(catalog, page, args?, keepState?)`. |
| `assets/specs` | Every page, as the JSON the server returns. |
| `Scenarios.kt` | The list of examples. It names a start page. It does not contain a spec. |
| `StageViewModel.kt` | The stack, flow state, and the actions above. |
| `PRIMITIVES.md` | How the catalog should grow, and what it should refuse. |
