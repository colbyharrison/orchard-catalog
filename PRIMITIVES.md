# Growing the catalog

The catalog is `Stack`, `Overlay`, `Text`, `Image`, `Button`, `List`, and `Field`. This note is about how that set should grow. Grid, Choice, and Slot are not in this build.

Most product screens still fit. The gaps are not another card style. They are layout the boxes cannot express, input `Field` cannot express, and things that should never be a primitive.

What is already possible, without a new type:

- Rows, carousels, and a one-field form. See `stand.json`, `fruit-list.json`, and `note.json`.
- Themes. A token on a `Stack` (`paper`, `night`, `leaf`). The button does not change. See `themes.json`.
- Tabs. The handler stamps which pile is visible. There is no Tab widget. See `counter.json`.
- A multi-screen flow. Navigation is a host action, not a primitive. See `checkout-basket.json`.

A team ships a page, a theme, or a handler. It does not ship a widget.

## Add a prop before a type

- `Field` is one string line. It needs `lines` and a keyboard (`text`, `number`, `email`) before anyone can type a quantity, a password, or a longer note.
- `Image` is a catalog key (`fig`), not a URL. A user photo is a `url` on the same primitive, not a second image type.
- `Button` and `Image` need a closed icon name (`chevron`, `plus`). The basket uses the text `+` and `–` because there is no glyph. See `checkout-basket.json`.
- `Stack` needs wrap, or a column count. A two-column stall is not a horizontal stack. `grow` is already a prop on the child. The parent row or column applies it.

## Then three primitives, in this order

| Primitive | Why the current set fails |
|---|---|
| `Grid` | `Stack` is one axis. A wrapping product grid, or columns that line up across rows, cannot be faked without the server pre-chunking rows. |
| `Choice` | `visible` is a boolean. Two piles work because the handler stamps `showSeason` and `showHeld`. Ten states means ten flags. `Choice` picks one named branch from a string in state. Still no expression language. |
| `Slot` | The escape for a map, a camera, or a payment sheet. The spec names one the client has registered (`"map"`). An unknown name is skipped, the same way `Badge` is skipped in `unknown.json`. |

## Do not add

Navigation, sheets that are really routes, themes, pull-to-refresh, and loading chrome stay on the host. A `Tabs` widget would undo `counter.json`. A divider is a styled `Stack`. A checkbox can be faked. Add a real switch control only when a team needs the platform toggle, not a button that says Saved.

## Still not expressible

- **Swipe, drag, long-press.** The only gestures are press and typing. Reorder and swipe-to-delete are not a layout problem.
- **Rules in the JSON.** Review stays disabled until the name is non-empty because `gateName` is Kotlin. The spec cannot say that. Keep it that way.
- **Inline rich text.** One `Text` node is one style. A sentence with one bold price is two nodes, or it is not expressible.
- **Empty and error branches, unless the handler stamps a boolean.** A list has one template. A mixed feed (header, fruit, promo, fruit) needs `Choice`, or the server splits the data.
- **Menus and chrome.** A child pinned to a corner of a sibling is an `Overlay`. A menu anchored to a button, a scrim, or a toast is still host chrome or a `Slot`, not a child of an `Overlay`.
- **Anything with its own lifecycle** (map, video, camera) unless that client build registered a `Slot` for it.

The catalog grows by a prop, then by `Grid` and `Choice`, and only then by a named `Slot`. It should not grow a widget every time a team has a new screen.
