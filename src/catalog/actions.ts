import { cloneState, setPath, asRecord } from "@/catalog/state";
import type { Json, LogEntry, State } from "@/catalog/types";

export type LogDraft = Omit<LogEntry, "id">;

export type Host = {
  scope: string;
  read: () => State;
  write: (mutate: (draft: State) => void) => void;
  log: (entry: LogDraft) => void;
  consumeFailure: () => boolean;
  navigate: (params: { [key: string]: Json }) => void | Promise<void>;
  back: () => void;
};

const tokens = new Map<string, number>();

function nextToken(key: string) {
  const value = (tokens.get(key) ?? 0) + 1;
  tokens.set(key, value);
  return value;
}

function money(cents: number) {
  return `$${(cents / 100).toFixed(2)}`;
}

function patchItem(
  draft: State,
  id: string,
  patch: (row: { [key: string]: Json }) => void,
) {
  const items = draft.items;
  if (!Array.isArray(items)) return;
  draft.items = items.map((item) => {
    const row = asRecord(item);
    if (!row || row.id !== id) return item;
    const next = { ...row };
    patch(next);
    return next;
  });
}

export async function mockBackend(name: string, fail: boolean) {
  await new Promise((resolve) => setTimeout(resolve, 700));
  if (fail) throw new Error(`${name} was rejected`);
}

export function createHandlers(host: Host): Record<string, (params: { [key: string]: Json }) => Promise<void>> {
  const issue = (key: string) => nextToken(`${host.scope}:${key}`);
  const live = (key: string) => tokens.get(`${host.scope}:${key}`);
  return {
    async setState(params) {
      const path = typeof params.path === "string" ? params.path : "";
      host.write((draft) => setPath(draft, path, params.value ?? null));
      host.log({ kind: "local", ok: true, title: "setState", detail: path || "missing path" });
    },

    async navigate(params) {
      await host.navigate(params);
    },

    async back() {
      host.back();
    },

    async setTab(params) {
      const tab = params.tab === "held" ? "held" : "season";
      host.write((draft) => {
        draft.tab = tab;
        draft.showSeason = tab === "season";
        draft.showHeld = tab === "held";
      });
      host.log({ kind: "local", ok: true, title: "setTab", detail: `${tab} · not a route` });
    },

    async sendNote() {
      const draftText = host.read().draft;
      const text = typeof draftText === "string" ? draftText.trim() : "";
      if (!text) {
        host.write((draft) => {
          draft.error = "Write a note first";
        });
        host.log({ kind: "local", ok: false, title: "sendNote", detail: "empty · no request" });
        return;
      }
      const token = issue("note");
      const fail = host.consumeFailure();
      host.write((draft) => {
        draft.error = "";
        draft.canSend = false;
        draft.sendLabel = "Sending";
      });
      host.log({ kind: "local", ok: true, title: "sendNote", detail: "shown immediately" });
      try {
        await mockBackend("sendNote", fail);
        if (live("note") !== token) return;
        host.write((draft) => {
          draft.canSend = true;
          draft.sendLabel = "Send";
          draft.draft = "";
          draft.error = "The stall has it.";
        });
        host.log({ kind: "backend", ok: true, title: "sendNote", detail: "confirmed" });
      } catch {
        if (live("note") !== token) return;
        host.write((draft) => {
          draft.canSend = true;
          draft.sendLabel = "Send";
          draft.error = "Didn't go through. The note stayed.";
        });
        host.log({ kind: "backend", ok: false, title: "sendNote", detail: "rejected · draft kept" });
      }
    },

    async gateName() {
      const current = host.read().name;
      const name = typeof current === "string" ? current.trim() : "";
      if (!name) {
        host.write((draft) => {
          draft.error = "A name is required";
        });
        host.log({ kind: "local", ok: false, title: "gateName", detail: "stayed on this screen" });
        return;
      }
      host.write((draft) => {
        draft.error = "";
      });
      host.log({ kind: "local", ok: true, title: "gateName", detail: "name stays on the flow" });
      await host.navigate({ screen: "checkout-confirm" });
    },

    async placeAndOpen() {
      const token = issue("receipt");
      const fail = host.consumeFailure();
      const snapshot = cloneState(host.read());
      host.write((draft) => {
        draft.canSubmit = false;
        draft.placeLabel = "Sending";
        draft.note = "Sending the slip";
      });
      host.log({ kind: "local", ok: true, title: "placeAndOpen", detail: "navigation waits on the mock" });
      try {
        await mockBackend("placeAndOpen", fail);
        if (live("receipt") !== token) return;
        host.write((draft) => {
          draft.canSubmit = false;
          draft.placeLabel = "Sent";
          draft.note = "The stall has the slip.";
        });
        host.log({ kind: "backend", ok: true, title: "placeAndOpen", detail: "confirmed · opening receipt" });
        await host.navigate({ screen: "receipt" });
      } catch {
        if (live("receipt") !== token) return;
        host.write((draft) => {
          draft.canSubmit = snapshot.canSubmit === true;
          draft.placeLabel = typeof snapshot.placeLabel === "string" ? snapshot.placeLabel : "Place order";
          draft.note = "Didn't go through. Still on this screen.";
        });
        host.log({ kind: "backend", ok: false, title: "placeAndOpen", detail: "rejected · no navigation" });
      }
    },

    async selectFruit(params) {
      const id = typeof params.id === "string" ? params.id : "";
      host.write((draft) => {
        const fruits = draft.fruits;
        if (Array.isArray(fruits)) {
          draft.fruits = fruits.map((item) => {
            const row = asRecord(item);
            if (!row) return item;
            return { ...row, card: row.id === id ? "selected" : "plain" };
          });
        }
        draft.selected = {
          name: params.name ?? "",
          image: params.image ?? "",
          detail: params.detail ?? "",
          price: params.price ?? "",
        };
      });
      const name = typeof params.name === "string" ? params.name : id;
      host.log({ kind: "local", ok: true, title: "selectFruit", detail: `${name} · no request` });
    },

    async saveItem(params) {
      const id = typeof params.id === "string" ? params.id : "";
      const name = typeof params.name === "string" ? params.name : id;
      const wasSaved = params.saved === true;
      const token = issue(id);
      const fail = host.consumeFailure();

      host.write((draft) => {
        patchItem(draft, id, (row) => {
          row.canSave = false;
          row.saveLabel = "Saving";
          row.note = wasSaved ? "Taking it off the list" : "Saving";
        });
      });
      host.log({
        kind: "local",
        ok: true,
        title: "saveItem",
        detail: `${name} · ${wasSaved ? "unsave" : "save"} shown immediately`,
      });

      try {
        await mockBackend("saveItem", fail);
        if (live(id) !== token) return;
        host.write((draft) => {
          patchItem(draft, id, (row) => {
            row.saved = !wasSaved;
            row.canSave = true;
            row.saveLabel = wasSaved ? "Save" : "Saved";
            row.note = wasSaved ? "On the counter" : "Held for you";
          });
        });
        host.log({ kind: "backend", ok: true, title: "saveItem", detail: `${name} · confirmed` });
      } catch {
        if (live(id) !== token) return;
        host.write((draft) => {
          patchItem(draft, id, (row) => {
            row.canSave = true;
            row.saveLabel = wasSaved ? "Saved" : "Save";
            row.note = "Didn't go through";
          });
        });
        host.log({ kind: "backend", ok: false, title: "saveItem", detail: `${name} · rejected, rolled back` });
      }
    },

    async changeQty(params) {
      const id = typeof params.id === "string" ? params.id : "";
      const name = typeof params.name === "string" ? params.name : id;
      const delta = typeof params.delta === "number" ? params.delta : 0;
      let nextQty = 0;
      host.write((draft) => {
        const lines = draft.lines;
        if (!Array.isArray(lines)) return;
        let total = 0;
        draft.lines = lines.map((item) => {
          const row = asRecord(item);
          if (!row) return item;
          const cents = typeof row.cents === "number" ? row.cents : 0;
          let qty = typeof row.qty === "number" ? row.qty : 1;
          if (row.id === id) qty = Math.max(1, qty + delta);
          total += cents * qty;
          if (row.id === id) nextQty = qty;
          return { ...row, qty, linePrice: money(cents * qty) };
        });
        draft.totalLabel = money(total);
      });
      host.log({ kind: "local", ok: true, title: "changeQty", detail: `${name} · ${nextQty} · no request` });
    },

    async placeOrder() {
      const token = issue("order");
      const fail = host.consumeFailure();
      const snapshot = cloneState(host.read());
      host.write((draft) => {
        draft.canSubmit = false;
        draft.placeLabel = "Sending";
        draft.note = "Sending the slip";
      });
      host.log({ kind: "local", ok: true, title: "placeOrder", detail: "button waits only for this call" });
      try {
        await mockBackend("placeOrder", fail);
        if (live("order") !== token) return;
        host.write((draft) => {
          draft.canSubmit = false;
          draft.placeLabel = "Sent";
          draft.note = "The stall has the slip.";
        });
        host.log({ kind: "backend", ok: true, title: "placeOrder", detail: "confirmed" });
      } catch {
        if (live("order") !== token) return;
        host.write((draft) => {
          draft.canSubmit = snapshot.canSubmit === true;
          draft.placeLabel = typeof snapshot.placeLabel === "string" ? snapshot.placeLabel : "Place order";
          draft.note = "Didn't go through. The quantities stayed.";
        });
        host.log({
          kind: "backend",
          ok: false,
          title: "placeOrder",
          detail: "rejected · quantities were never part of the request",
        });
      }
    },
  };
}
