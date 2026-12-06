# Orchard

A native Android demo of a catalog renderer. Jetpack Compose draws a closed catalog. The spec may only use `Stack`, `Text`, `Image`, `Button`, `List`, and `Field`.

The app does not know about a fruit stand, a checkout flow, or a promo. Those are pages. `CatalogServer.request` returns the spec for a page id. It is a class in the app, not an HTTP server.

## Request

```json
{ "catalog": 4, "page": "stand" }
{ "catalog": 4, "page": "fruit-detail", "args": { "name": "Black fig" } }
{ "catalog": 4, "page": "checkout-details", "keepState": true }
```

`catalog` is the version this client speaks. `args` are copied only onto keys the page's initial state already has. `keepState` returns the spec and `state: null`, so a multi-screen flow keeps the bag it already has. Back does not ask again. A quantity change does not ask at all.

Unknown primitives are skipped. Unknown actions are logged and that press stops. A theme is a token on a `Stack` (`paper`, `night`, `leaf`), not a new widget.

## What to read

| File | Role |
|---|---|
| `CatalogRenderer.kt` | The switch. |
| `CatalogServer.kt` | `request(catalog, page, args?, keepState?)`. |
| `assets/specs` | Every page, as the JSON the server returns. The first four are catalog 3. The rest are catalog 4. |
| `Scenarios.kt` | The list of examples. It names a start page. It does not contain a spec. |
| `StageViewModel.kt` | The stack, flow state, and action handlers. |
| `PRIMITIVES.md` | How the catalog should grow, and what it should refuse. |

## Open it

Open this folder in Android Studio and run `app` on a device or emulator. Catalog version is 4. minSdk 26.

Fruit photos are in `app/src/main/assets/fruits`.
