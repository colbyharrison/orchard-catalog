# Orchard

A native Android demo of a catalog renderer. Jetpack Compose draws a JSON spec. The spec may only use `Stack`, `Text`, `Image`, `Button`, and `List`.

The phone does not know about a fruit stand, a save row, or an order slip. Those are four specs in `app/src/main/assets/specs`.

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

## Later examples

The Android app is unchanged. It is still those four screens, catalog 3.

`preview/` is the reference host that came after. It is TypeScript, not another Android module. Page loads go through an in-process class, `CatalogServer.request`, with `{ catalog, page, args?, keepState? }`. That class is not an HTTP server. The Android renderer has not been ported to catalog 4, Field, themes, or page navigation.

See [preview/README.md](preview/README.md).
