import type { Json, State } from "@/catalog/types";

export function readPath(scope: Json, path: string): Json | undefined {
  const parts = path.split("/").filter(Boolean);
  let current: Json | undefined = scope;
  for (const part of parts) {
    if (Array.isArray(current)) {
      const index = Number(part);
      current = Number.isInteger(index) ? current[index] : undefined;
      continue;
    }
    if (current == null || typeof current !== "object") return undefined;
    current = current[part];
  }
  return current;
}

export function setPath(root: State, path: string, value: Json) {
  const parts = path.split("/").filter(Boolean);
  if (parts.length === 0) return;
  let current: { [key: string]: Json } = root;
  for (let i = 0; i < parts.length - 1; i++) {
    const key = parts[i];
    if (!key) return;
    const next = current[key];
    if (next == null || typeof next !== "object" || Array.isArray(next)) {
      const created: { [key: string]: Json } = {};
      current[key] = created;
      current = created;
    } else {
      current = next;
    }
  }
  const leaf = parts[parts.length - 1];
  if (leaf) current[leaf] = value;
}

export function isBinding(value: Json): value is { $state: string } {
  if (value == null || typeof value !== "object" || Array.isArray(value)) return false;
  const keys = Object.keys(value);
  return keys.length === 1 && keys[0] === "$state" && typeof value.$state === "string";
}

export function resolveValue(value: Json, scope: Json): Json {
  if (!isBinding(value)) return value;
  const found = readPath(scope, value.$state);
  return found === undefined ? null : found;
}

export function resolveParams(
  params: { [key: string]: Json } | undefined,
  scope: Json,
): { [key: string]: Json } {
  if (!params) return {};
  const resolved: { [key: string]: Json } = {};
  for (const [key, value] of Object.entries(params)) {
    resolved[key] = resolveValue(value, scope);
  }
  return resolved;
}

export function asText(value: Json | undefined): string {
  if (typeof value === "string") return value;
  if (typeof value === "number" || typeof value === "boolean") return String(value);
  return "";
}

export function asBool(value: Json | undefined, fallback: boolean): boolean {
  if (typeof value === "boolean") return value;
  return fallback;
}

export function asArray(value: Json | undefined): Json[] {
  return Array.isArray(value) ? value : [];
}

export function asRecord(value: Json | undefined): { [key: string]: Json } | null {
  if (value == null || typeof value !== "object" || Array.isArray(value)) return null;
  return value;
}

export function cloneState(state: State): State {
  return structuredClone(state);
}
