# Orchard

Two clients for the same catalog idea. A screen is a JSON spec. The client only knows the primitives. It does not know about a fruit stand, a save row, or an order slip.

## Android

Jetpack Compose. Catalog version 3. Primitives: `Stack`, `Text`, `Image`, `Button`, and `List`.

The four specs are in `app/src/main/assets/specs`. Fruit photos are in `app/src/main/assets/fruits`.

| File | Role |
|---|---|
| `app/src/main/java/dev/catalog/orchard/CatalogRenderer.kt` | The switch. Unknown types render nothing. |
| `app/src/main/java/dev/catalog/orchard/StageViewModel.kt` | Action handlers and the mock backend. |
| `app/src/main/java/dev/catalog/orchard/Spec.kt` | Flat spec: `root`, `elements`, `on.press`. |

Open this folder in Android Studio and run `app`. minSdk 26. `gradlew` and the wrapper jar are in the repo.

`selectFruit`, `changeQty`, and `setState` only write local state. `saveItem` and `placeOrder` write local state first, then wait 700ms on a mock. "Fail next request" rejects that mock and the handler rolls the optimistic write back.

The Android app is still those four screens. It has not been ported to catalog 4.

## Web

The rest of the work is in this repo, not a trimmed preview folder. Catalog version 4. The host is `src/components/orchard.tsx`. Specs and the in-process `CatalogServer` are under `src/catalog`.

```
npm install
npm run dev
```

The dev server listens on port 8080.

`CatalogServer.request` takes `{ catalog, page, args?, keepState? }`. It is a class in the app, not an HTTP server. `args` are copied only onto keys the page already has. `keepState: true` returns the spec and `state: null`, so a flow keeps the bag it already has. Back and local edits do not call it.

Primitives: `Stack`, `Text`, `Image`, `Button`, `List`, and `Field`. The original four screens are still catalog 3 JSON in `src/catalog/specs`. The later ten are built in `src/catalog/scale.ts`.

Themes are CSS tokens on a Stack (`paper`, `night`, `leaf`), not new widgets.
