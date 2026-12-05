import type { Spec } from "@/catalog/types";

const known = new Set(["Stack", "Text", "Image", "Button", "List", "Field"]);

export function unknownTypes(spec: Spec): string[] {
  const found = new Set<string>();
  for (const element of Object.values(spec.elements)) {
    if (!known.has(element.type)) found.add(element.type);
  }
  return [...found];
}
