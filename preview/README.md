# Preview host

This is the reference client that grew past the four Android screens. It is not an Android module. Imports use the `@/catalog` alias from the browser host that ran it.

## Request

`CatalogServer` in `src/catalog/server.ts` is an in-process class. It is not an HTTP server.

```json
{ "catalog": 4, "page": "stand" }
```

A request is `{ catalog, page, args?, keepState? }`.

- `catalog` is the version this client speaks (4).
- `page` is a globally unique page id.
- `args` are copied only onto keys the page's initial state already has.
- `keepState: true` returns the spec and `state: null`. The host keeps the flow bag.

Back and local edits do not call `request`. Mutations such as `saveItem` and `placeOrder` still wait on a separate in-process mock. They are not page fetches.

## Catalog

Primitives: `Stack`, `Text`, `Image`, `Button`, `List`, `Field`. Unknown types are skipped. Unknown actions log and stop that press.

Themes are CSS tokens on a Stack (`paper`, `night`, `leaf`), not new widgets. Teams add screens and themes. They do not add primitives.

## Layout

| Path | Role |
|---|---|
| `src/catalog/server.ts` | The class. |
| `src/catalog/registry.ts` | Page id to spec and initial state. |
| `src/catalog/scale.ts` | Ten later examples, built by `spec()`, not JSON files. |
| `src/catalog/specs/` | The original four screens, still catalog 3. |
| `src/catalog/actions.ts` | Named handlers. |
| `src/catalog/renderer.tsx` | The switch. |
| `src/components/orchard.tsx` | The host: stack, flow, and the request panel. |
| `src/styles.css` | Theme tokens. |

The Android app at the repo root was not updated for these examples.
