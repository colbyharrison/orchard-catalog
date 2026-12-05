# Orchard

A native Android demo of a catalog renderer. Jetpack Compose draws a JSON spec. The spec may only use `Stack`, `Text`, `Image`, `Button`, and `List`.

The phone does not know about a fruit stand, a save row, or an order slip. Those are four specs in `app/src/main/assets/specs`. The same files drive the browser preview.

## What to read

| File | Role |
|---|---|
| `CatalogRenderer.kt` | The switch. Unknown types render nothing. |
| `StageViewModel.kt` | Action handlers and the mock backend. |
| `Spec.kt` | Flat spec: `root`, `elements`, `on.press`. |
| `assets/specs` | The layouts. |

## Actions

`selectFruit`, `changeQty`, and `setState` only write local state. `saveItem` and `placeOrder` write local state first, then wait 700ms on a mock. "Fail next request" rejects that mock and the handler rolls the optimistic write back. A second tap while one is in flight ignores the stale response.

## Open it

Open this folder in Android Studio and run `app` on a device or emulator. Catalog version is 3. minSdk 26.
