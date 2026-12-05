import { scaleScenarios } from "@/catalog/scale";
import holdSpec from "@/catalog/specs/hold.json";
import holdState from "@/catalog/specs/hold.state.json";
import orderSpec from "@/catalog/specs/order.json";
import orderState from "@/catalog/specs/order.state.json";
import savesSpec from "@/catalog/specs/saves.json";
import savesState from "@/catalog/specs/saves.state.json";
import standSpec from "@/catalog/specs/stand.json";
import standState from "@/catalog/specs/stand.state.json";
import type { Spec, State } from "@/catalog/types";

export type PageRecord = {
  spec: Spec;
  state: State;
};

const pages = new Map<string, PageRecord>();

function add(id: string, spec: Spec, state: State) {
  if (pages.has(id)) throw new Error(`duplicate page ${id}`);
  pages.set(id, { spec, state });
}

add("stand", standSpec as Spec, standState as State);
add("saves", savesSpec as Spec, savesState as State);
add("order", orderSpec as Spec, orderState as State);
add("hold", holdSpec as Spec, holdState as State);

for (const scenario of scaleScenarios) {
  for (const [id, screen] of Object.entries(scenario.screens)) {
    add(id, screen.spec, screen.state);
  }
}

export function readPage(id: string): PageRecord | undefined {
  const found = pages.get(id);
  if (!found) return undefined;
  return {
    spec: structuredClone(found.spec),
    state: structuredClone(found.state),
  };
}
