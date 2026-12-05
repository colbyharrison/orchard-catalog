import type { ElementNode, Json, Scenario, Spec, State } from "@/catalog/types";

type Node = ElementNode;

function spec(elements: { [id: string]: Node }): Spec {
  return { catalogVersion: 4, root: "screen", elements };
}

function text(value: Json, style = "body", extra?: { [key: string]: Json }): Node {
  return { type: "Text", props: { text: value, style, ...extra } };
}

function button(label: Json, press: Node["on"], style = "primary", enabled?: Json): Node {
  return {
    type: "Button",
    props: { label, style, ...(enabled === undefined ? {} : { enabled }) },
    on: press,
  };
}

const backButton: Node = button("Back", { press: { action: "back" } }, "quiet");

const basketLines: Json[] = [
  { id: "persimmon", name: "Persimmon", qty: 2, cents: 300, linePrice: "$6.00" },
  { id: "pear", name: "Bosc pear", qty: 1, cents: 250, linePrice: "$2.50" },
];

const flowState: State = {
  lines: basketLines,
  totalLabel: "$8.50",
  name: "",
  error: "",
  note: "",
  placeLabel: "Place order",
  canSubmit: true,
};

function qtyLine(): { [id: string]: Node } {
  return {
    line: {
      type: "Stack",
      props: { direction: "horizontal", gap: "sm", align: "center" },
      children: ["lineName", "qty", "linePrice"],
    },
    lineName: text({ $state: "/name" }, "body", { grow: true }),
    qty: {
      type: "Stack",
      props: { direction: "horizontal", gap: "sm", align: "center" },
      children: ["minus", "qtyLabel", "plus"],
    },
    minus: button("–", {
      press: {
        action: "changeQty",
        params: { id: { $state: "/id" }, name: { $state: "/name" }, delta: -1 },
      },
    }, "quiet"),
    qtyLabel: text({ $state: "/qty" }),
    plus: button("+", {
      press: {
        action: "changeQty",
        params: { id: { $state: "/id" }, name: { $state: "/name" }, delta: 1 },
      },
    }, "quiet"),
    linePrice: text({ $state: "/linePrice" }, "price"),
  };
}

export const scaleScenarios: Scenario[] = [
  {
    id: "themes",
    group: "Scale",
    kicker: "1 · Themes, not widgets",
    title: "Three stalls, one card",
    summary: "A team ships a theme token. The button primitive does not change.",
    flow: false,
    start: "themes",
    screens: {
      themes: {
        spec: spec({
          screen: {
            type: "Stack",
            props: { direction: "vertical", gap: "md", theme: { $state: "/theme" } },
            children: ["kicker", "name", "photo", "themes"],
          },
          kicker: text("Same spec", "caption"),
          name: text({ $state: "/name" }, "title"),
          photo: { type: "Image", props: { image: "persimmon", frame: "hero" } },
          themes: {
            type: "Stack",
            props: { direction: "horizontal", gap: "sm" },
            children: ["paper", "night", "leaf"],
          },
          paper: button("Paper", { press: { action: "setState", params: { path: "/theme", value: "paper" } } }, "quiet"),
          night: button("Night", { press: { action: "setState", params: { path: "/theme", value: "night" } } }, "quiet"),
          leaf: button("Leaf", { press: { action: "setState", params: { path: "/theme", value: "leaf" } } }, "quiet"),
        }),
        state: { theme: "paper", name: "Persimmon" },
      },
    },
  },
  {
    id: "doors",
    group: "Scale",
    kicker: "2 · A stack of screens",
    title: "Department doors",
    summary: "Navigate asks the mock for a page id. Back does not ask again.",
    flow: false,
    start: "doors",
    screens: {
      doors: {
        spec: spec({
          screen: { type: "Stack", props: { direction: "vertical", gap: "md" }, children: ["kicker", "title", "produce", "checkout"] },
          kicker: text("Where to", "caption"),
          title: text("The market", "title"),
          produce: button("Produce", { press: { action: "navigate", params: { screen: "doors-room", name: "Produce" } } }),
          checkout: button("Checkout", { press: { action: "navigate", params: { screen: "doors-room", name: "Checkout" } } }, "quiet"),
        }),
        state: {},
      },
      "doors-room": {
        spec: spec({
          screen: { type: "Stack", props: { direction: "vertical", gap: "md" }, children: ["kicker", "title", "body", "back"] },
          kicker: text("Department", "caption"),
          title: text({ $state: "/name" }, "title"),
          body: text("This screen did not contain the menu. It only received a name."),
          back: backButton,
        }),
        state: { name: "" },
      },
    },
  },
  {
    id: "detail",
    group: "Scale",
    kicker: "3 · Arguments",
    title: "Open a fruit",
    summary: "The detail page has no list. The mock returns that spec, and the tapped row is copied onto its state.",
    flow: false,
    start: "fruit-list",
    screens: {
      "fruit-list": {
        spec: spec({
          screen: { type: "Stack", props: { direction: "vertical", gap: "md" }, children: ["title", "list"] },
          title: text("On the table", "title"),
          list: { type: "List", props: { direction: "vertical", data: { $state: "/fruits" } }, children: ["row"] },
          row: {
            type: "Stack",
            props: { direction: "horizontal", gap: "sm", align: "center" },
            children: ["thumb", "copy"],
            on: {
              press: {
                action: "navigate",
                params: {
                  screen: "fruit-detail",
                  name: { $state: "/name" },
                  image: { $state: "/image" },
                  detail: { $state: "/detail" },
                  price: { $state: "/price" },
                },
              },
            },
          },
          thumb: { type: "Image", props: { image: { $state: "/image" }, frame: "thumb" } },
          copy: { type: "Stack", props: { direction: "vertical", gap: "sm", grow: true }, children: ["rowName", "rowPrice"] },
          rowName: text({ $state: "/name" }),
          rowPrice: text({ $state: "/price" }, "price"),
        }),
        state: {
          fruits: [
            { id: "fig", name: "Black fig", image: "fig", detail: "Split open, almost jam.", price: "$4.50" },
            { id: "pear", name: "Bosc pear", image: "pear", detail: "Russet skin, crisp now.", price: "$2.50" },
            { id: "apple", name: "Honeycrisp", image: "apple", detail: "Loud crunch.", price: "$2.00" },
          ],
        },
      },
      "fruit-detail": {
        spec: spec({
          screen: { type: "Stack", props: { direction: "vertical", gap: "md" }, children: ["photo", "name", "price", "blurb", "back"] },
          photo: { type: "Image", props: { image: { $state: "/image" }, frame: "hero" } },
          name: text({ $state: "/name" }, "title"),
          price: text({ $state: "/price" }, "price"),
          blurb: text({ $state: "/detail" }),
          back: backButton,
        }),
        state: { name: "", image: "", detail: "", price: "" },
      },
    },
  },
  {
    id: "tabs",
    group: "Scale",
    kicker: "4 · Not every change is a route",
    title: "Two piles",
    summary: "The handler stamps which pile is visible. The stack depth stays one.",
    flow: false,
    start: "counter",
    screens: {
      counter: {
        spec: spec({
          screen: { type: "Stack", props: { direction: "vertical", gap: "md" }, children: ["title", "switcher", "season", "held"] },
          title: text("The counter", "title"),
          switcher: { type: "Stack", props: { direction: "horizontal", gap: "sm" }, children: ["seasonTab", "heldTab"] },
          seasonTab: button("In season", { press: { action: "setTab", params: { tab: "season" } } }, "quiet"),
          heldTab: button("Held", { press: { action: "setTab", params: { tab: "held" } } }, "quiet"),
          season: {
            type: "Stack",
            props: { direction: "vertical", gap: "sm", visible: { $state: "/showSeason" } },
            children: ["seasonCopy"],
          },
          seasonCopy: text("Persimmons, figs, and pears. Still on the table."),
          held: {
            type: "Stack",
            props: { direction: "vertical", gap: "sm", visible: { $state: "/showHeld" } },
            children: ["heldCopy"],
          },
          heldCopy: text("Nothing is held yet. This pile is the other local flag."),
        }),
        state: { tab: "season", showSeason: true, showHeld: false },
      },
    },
  },
  {
    id: "note",
    group: "Scale",
    kicker: "5 · One new primitive",
    title: "A note to the stall",
    summary: "Field is the only catalog addition. Empty input never starts a request. The handler writes the error.",
    flow: false,
    start: "note",
    screens: {
      note: {
        spec: spec({
          screen: { type: "Stack", props: { direction: "vertical", gap: "md" }, children: ["title", "field", "error", "send"] },
          title: text("Leave a note", "title"),
          field: {
            type: "Field",
            props: { value: { $state: "/draft" }, placeholder: "For the stall" },
            on: { change: { action: "setState", params: { path: "/draft", value: { $input: true } } } },
          },
          error: text({ $state: "/error" }, "caption"),
          send: button({ $state: "/sendLabel" }, { press: { action: "sendNote" } }, "primary", { $state: "/canSend" }),
        }),
        state: { draft: "", error: "", sendLabel: "Send", canSend: true },
      },
    },
  },
  {
    id: "checkout",
    group: "Scale",
    kicker: "6 · One flow, many screens",
    title: "Basket, then a name",
    summary: "Each step is a page request. Back does not ask again, and it does not rebuild the basket.",
    flow: true,
    start: "checkout-basket",
    screens: {
      "checkout-basket": {
        spec: spec({
          screen: { type: "Stack", props: { direction: "vertical", gap: "md" }, children: ["title", "lines", "total", "next"] },
          title: text("Basket", "title"),
          lines: { type: "List", props: { direction: "vertical", data: { $state: "/lines" } }, children: ["line"] },
          ...qtyLine(),
          total: text({ $state: "/totalLabel" }, "title"),
          next: button("Add a name", { press: { action: "navigate", params: { screen: "checkout-details" } } }),
        }),
        state: flowState,
      },
      "checkout-details": {
        spec: spec({
          screen: { type: "Stack", props: { direction: "vertical", gap: "md" }, children: ["title", "field", "error", "next", "back"] },
          title: text("Who is this for", "title"),
          field: {
            type: "Field",
            props: { value: { $state: "/name" }, placeholder: "Name" },
            on: { change: { action: "setState", params: { path: "/name", value: { $input: true } } } },
          },
          error: text({ $state: "/error" }, "caption"),
          next: button("Review", { press: { action: "gateName" } }),
          back: backButton,
        }),
        state: flowState,
      },
      "checkout-confirm": {
        spec: spec({
          screen: { type: "Stack", props: { direction: "vertical", gap: "md" }, children: ["title", "who", "total", "back"] },
          title: text("Review", "title"),
          who: text({ $state: "/name" }),
          total: text({ $state: "/totalLabel" }, "title"),
          back: backButton,
        }),
        state: flowState,
      },
    },
  },
  {
    id: "inflight",
    group: "Scale",
    kicker: "7 · A request outlives a screen",
    title: "Save, then look away",
    summary: "Start a save, then open another page. The ticket stays on the list frame underneath.",
    flow: false,
    start: "inflight",
    screens: {
      inflight: {
        spec: spec({
          screen: { type: "Stack", props: { direction: "vertical", gap: "md" }, children: ["title", "list", "look"] },
          title: text("One fig", "title"),
          list: { type: "List", props: { direction: "vertical", data: { $state: "/items" } }, children: ["row"] },
          row: {
            type: "Stack",
            props: { direction: "horizontal", gap: "sm", align: "center" },
            children: ["thumb", "copy", "save"],
          },
          thumb: { type: "Image", props: { image: { $state: "/image" }, frame: "thumb" } },
          copy: { type: "Stack", props: { direction: "vertical", gap: "sm", grow: true }, children: ["name", "note"] },
          name: text({ $state: "/name" }),
          note: text({ $state: "/note" }, "caption"),
          save: button(
            { $state: "/saveLabel" },
            { press: { action: "saveItem", params: { id: { $state: "/id" }, name: { $state: "/name" }, saved: { $state: "/saved" } } } },
            "quiet",
            { $state: "/canSave" },
          ),
          look: button("Look away", { press: { action: "navigate", params: { screen: "inflight-aside" } } }),
        }),
        state: {
          items: [
            {
              id: "fig",
              name: "Black fig",
              image: "fig",
              saved: false,
              canSave: true,
              saveLabel: "Save",
              note: "On the counter",
            },
          ],
        },
      },
      "inflight-aside": {
        spec: spec({
          screen: { type: "Stack", props: { direction: "vertical", gap: "md" }, children: ["title", "body", "back"] },
          title: text("Looking away", "title"),
          body: text("The save is still on the screen underneath. Back will show whatever the mock decided."),
          back: backButton,
        }),
        state: {},
      },
    },
  },
  {
    id: "unknown",
    group: "Scale",
    kicker: "8 · Forward compatible",
    title: "A widget this build skips",
    summary: "Badge is not in the catalog, and shareSheet is not a handler. The title and the note still render.",
    flow: false,
    start: "unknown",
    screens: {
      unknown: {
        spec: spec({
          screen: { type: "Stack", props: { direction: "vertical", gap: "md" }, children: ["title", "badge", "body", "share"] },
          title: text("Still a screen", "title"),
          badge: { type: "Badge", props: { text: "New" } },
          body: text("If a newer spec arrives, this client leaves a hole instead of crashing."),
          share: button("Share", { press: { action: "shareSheet" } }, "quiet"),
        }),
        state: {},
      },
    },
  },
  {
    id: "teams",
    group: "Scale",
    kicker: "9 · Two teams, one screen",
    title: "Produce beside promo",
    summary: "Each region names a theme. Neither team adds a primitive, and neither owns the screen.",
    flow: false,
    start: "teams",
    screens: {
      teams: {
        spec: spec({
          screen: { type: "Stack", props: { direction: "vertical", gap: "md" }, children: ["produce", "promo"] },
          produce: {
            type: "Stack",
            props: { direction: "vertical", gap: "sm", theme: "paper" },
            children: ["produceKicker", "produceName"],
          },
          produceKicker: text("Produce", "caption"),
          produceName: text("Black fig", "title"),
          promo: {
            type: "Stack",
            props: { direction: "vertical", gap: "sm", theme: "night" },
            children: ["promoKicker", "promoLine", "promoButton", "promoNote"],
          },
          promoKicker: text("Promo", "caption"),
          promoLine: text("Tonight only, the fig is cut."),
          promoButton: button("Remind me", { press: { action: "setState", params: { path: "/note", value: "Reminder kept on the device." } } }, "primary"),
          promoNote: text({ $state: "/note" }, "caption"),
        }),
        state: { note: "" },
      },
    },
  },
  {
    id: "receipt",
    group: "Scale",
    kicker: "10 · Navigate after the network",
    title: "Receipt, or stay",
    summary: "The handler asks for the receipt page only after the mock accepts. Failure leaves you here.",
    flow: true,
    start: "receipt-confirm",
    screens: {
      "receipt-confirm": {
        spec: spec({
          screen: { type: "Stack", props: { direction: "vertical", gap: "md" }, children: ["title", "total", "note", "place"] },
          title: text("Send the slip", "title"),
          total: text({ $state: "/totalLabel" }, "title"),
          note: text({ $state: "/note" }, "caption"),
          place: button({ $state: "/placeLabel" }, { press: { action: "placeAndOpen" } }, "primary", { $state: "/canSubmit" }),
        }),
        state: { ...flowState },
      },
      receipt: {
        spec: spec({
          screen: { type: "Stack", props: { direction: "vertical", gap: "md" }, children: ["kicker", "title", "note", "back"] },
          kicker: text("Receipt", "caption"),
          title: text("Sent", "title"),
          note: text({ $state: "/note" }),
          back: backButton,
        }),
        state: flowState,
      },
    },
  },
];
