import { PAGE_DELAY_MS } from "@/catalog/contract";
import { readPage } from "@/catalog/registry";
import type { Json, Spec, State } from "@/catalog/types";

export type PageRequest = {
  catalog: number;
  page: string;
  args?: { [key: string]: Json };
  keepState?: boolean;
};

export type PageResponse = {
  page: string;
  spec: Spec;
  state: State | null;
};

function isArgs(value: unknown): value is { [key: string]: Json } {
  return value != null && typeof value === "object" && !Array.isArray(value);
}

export class CatalogServer {
  async request(input: PageRequest, fail = false): Promise<PageResponse> {
    await new Promise((resolve) => setTimeout(resolve, PAGE_DELAY_MS));
    if (fail) throw new Error("rejected");
    if (typeof input.catalog !== "number" || !Number.isInteger(input.catalog)) {
      throw new Error("catalog must be an integer");
    }
    if (typeof input.page !== "string" || input.page.length === 0) {
      throw new Error("page must be an id");
    }
    if (input.args !== undefined && !isArgs(input.args)) {
      throw new Error("args must be an object");
    }
    const found = readPage(input.page);
    if (!found) throw new Error(`no page ${input.page}`);
    if (found.spec.catalogVersion > input.catalog) {
      throw new Error(`${input.page} needs catalog ${found.spec.catalogVersion}`);
    }
    if (input.keepState) {
      return { page: input.page, spec: found.spec, state: null };
    }
    const state = found.state;
    for (const [key, value] of Object.entries(input.args ?? {})) {
      if (Object.prototype.hasOwnProperty.call(state, key)) state[key] = value;
    }
    return { page: input.page, spec: found.spec, state };
  }
}

export const catalogServer = new CatalogServer();
