import type { ReactNode } from "react";
import { asArray, asBool, asRecord, asText, resolveValue } from "@/catalog/state";
import type { ActionCall, ElementNode, Json, Spec } from "@/catalog/types";

const images: Record<string, string> = {
  persimmon: "/fruits/persimmon.jpg",
  fig: "/fruits/fig.jpg",
  pear: "/fruits/pear.jpg",
  orange: "/fruits/orange.jpg",
  apple: "/fruits/apple.jpg",
};

const gapClass: Record<string, string> = {
  sm: "gap-2",
  md: "gap-4",
  lg: "gap-6",
};

const known = new Set(["Stack", "Text", "Image", "Button", "List", "Field"]);

type PressHandler = (calls: ActionCall[], scope: Json) => void;
type ChangeHandler = (calls: ActionCall[], scope: Json, input: string) => void;

function callsOf(on: ElementNode["on"], key: "press" | "change"): ActionCall[] {
  const value = on?.[key];
  if (!value) return [];
  return Array.isArray(value) ? value : [value];
}

function prop(element: ElementNode, key: string, scope: Json): Json {
  const raw = element.props?.[key];
  if (raw === undefined) return null;
  return resolveValue(raw, scope);
}

function shown(element: ElementNode, scope: Json) {
  if (element.props?.visible === undefined) return true;
  return asBool(resolveValue(element.props.visible, scope), true);
}

export function CatalogView({
  spec,
  scope,
  onPress,
  onChange,
}: {
  spec: Spec;
  scope: Json;
  onPress: PressHandler;
  onChange: ChangeHandler;
}) {
  return <Node spec={spec} id={spec.root} scope={scope} onPress={onPress} onChange={onChange} seen={new Set()} />;
}

function Node({
  spec,
  id,
  scope,
  onPress,
  onChange,
  seen,
}: {
  spec: Spec;
  id: string;
  scope: Json;
  onPress: PressHandler;
  onChange: ChangeHandler;
  seen: Set<string>;
}) {
  if (seen.has(id)) return null;
  const element = spec.elements[id];
  if (!element || !known.has(element.type) || !shown(element, scope)) return null;
  const nextSeen = new Set(seen);
  nextSeen.add(id);

  const child = (childId: string, childScope: Json) => (
    <Node
      key={childId}
      spec={spec}
      id={childId}
      scope={childScope}
      onPress={onPress}
      onChange={onChange}
      seen={nextSeen}
    />
  );

  if (element.type === "Stack") {
    return <StackView element={element} scope={scope} onPress={onPress} child={child} />;
  }
  if (element.type === "Text") return <TextView element={element} scope={scope} />;
  if (element.type === "Image") return <ImageView element={element} scope={scope} />;
  if (element.type === "Button") return <ButtonView element={element} scope={scope} onPress={onPress} />;
  if (element.type === "Field") return <FieldView element={element} scope={scope} onChange={onChange} />;
  if (element.type === "List") {
    return <ListView element={element} spec={spec} scope={scope} onPress={onPress} onChange={onChange} seen={nextSeen} />;
  }
  return null;
}

function StackView({
  element,
  scope,
  onPress,
  child,
}: {
  element: ElementNode;
  scope: Json;
  onPress: PressHandler;
  child: (id: string, scope: Json) => ReactNode;
}) {
  const direction = asText(prop(element, "direction", scope)) === "horizontal" ? "horizontal" : "vertical";
  const gap = gapClass[asText(prop(element, "gap", scope))] ?? "gap-4";
  const align = asText(prop(element, "align", scope)) === "center" ? "items-center" : "items-stretch";
  const style = asText(prop(element, "style", scope));
  const theme = asText(prop(element, "theme", scope));
  const grow = prop(element, "grow", scope) === true;
  const press = callsOf(element.on, "press");
  const frame =
    style === "selected" ? "ring-2 ring-accent" : style === "plain" ? "ring-1 ring-line" : "";
  const pad = style === "selected" || style === "plain" ? "rounded-card bg-surface p-2" : "";
  const themeClass =
    theme === "paper" || theme === "night" || theme === "leaf" ? `theme-${theme} rounded-card bg-bg p-3 text-ink` : "";
  const className = [
    "flex w-full",
    direction === "horizontal" ? "flex-row" : "flex-col",
    gap,
    align,
    frame,
    pad,
    themeClass,
    grow ? "min-w-0 flex-1" : "",
    press.length > 0 ? "pressable border-0 bg-transparent p-0 text-left font-sans" : "",
  ].join(" ");

  const body = (element.children ?? []).map((id) => child(id, scope));
  if (press.length === 0) return <div className={className}>{body}</div>;
  return (
    <button type="button" className={className} onClick={() => onPress(press, scope)}>
      {body}
    </button>
  );
}

function TextView({ element, scope }: { element: ElementNode; scope: Json }) {
  const text = asText(resolveValue(element.props?.text ?? "", scope));
  if (!text) return null;
  const style = asText(prop(element, "style", scope));
  const grow = prop(element, "grow", scope) === true;
  const look =
    style === "title"
      ? "font-display text-3xl leading-tight text-ink"
      : style === "caption"
        ? "text-sm leading-5 text-muted"
        : style === "price"
          ? "text-sm font-medium whitespace-nowrap text-leaf"
          : "text-base leading-6 text-ink";
  return <p className={`${look} ${grow ? "min-w-0 flex-1 truncate" : ""}`}>{text}</p>;
}

function ImageView({ element, scope }: { element: ElementNode; scope: Json }) {
  const key = asText(prop(element, "image", scope));
  const src = images[key];
  const frame = asText(prop(element, "frame", scope));
  const box =
    frame === "hero"
      ? "aspect-[4/3] w-full rounded-card"
      : frame === "thumb"
        ? "size-16 shrink-0 rounded-xl"
        : "aspect-square w-full rounded-xl";
  if (!src) return <div className={`${box} bg-leaf-soft`} />;
  return <img src={src} alt="" className={`${box} object-cover`} />;
}

function ButtonView({
  element,
  scope,
  onPress,
}: {
  element: ElementNode;
  scope: Json;
  onPress: PressHandler;
}) {
  const label = asText(prop(element, "label", scope));
  const style = asText(prop(element, "style", scope));
  const enabled = asBool(resolveValue(element.props?.enabled ?? true, scope), true);
  const quiet = style === "quiet";
  const press = callsOf(element.on, "press");
  const compact = label.length > 0 && label.length <= 2;
  return (
    <button
      type="button"
      disabled={!enabled || press.length === 0}
      onClick={() => onPress(press, scope)}
      className={[
        "pressable inline-flex min-h-11 shrink-0 items-center justify-center rounded-full border-0 text-sm font-medium font-sans",
        compact ? "w-11 px-0" : "px-4",
        quiet ? "bg-leaf-soft text-leaf" : "bg-accent text-accent-ink",
        "disabled:opacity-50",
      ].join(" ")}
    >
      {label}
    </button>
  );
}

function FieldView({
  element,
  scope,
  onChange,
}: {
  element: ElementNode;
  scope: Json;
  onChange: ChangeHandler;
}) {
  const value = asText(prop(element, "value", scope));
  const placeholder = asText(prop(element, "placeholder", scope));
  const change = callsOf(element.on, "change");
  return (
    <input
      value={value}
      placeholder={placeholder}
      onChange={(event) => onChange(change, scope, event.target.value)}
      className="min-h-11 w-full rounded-xl border border-line bg-surface px-3 text-base text-ink"
    />
  );
}

function ListView({
  element,
  spec,
  scope,
  onPress,
  onChange,
  seen,
}: {
  element: ElementNode;
  spec: Spec;
  scope: Json;
  onPress: PressHandler;
  onChange: ChangeHandler;
  seen: Set<string>;
}) {
  const direction = asText(prop(element, "direction", scope)) === "horizontal" ? "horizontal" : "vertical";
  const rows = asArray(resolveValue(element.props?.data ?? null, scope));
  const template = element.children?.[0];
  if (!template) return null;
  return (
    <div
      className={
        direction === "horizontal" ? "-mx-1 flex w-full min-w-0 gap-3 overflow-x-auto px-1 pb-1" : "flex w-full flex-col gap-4"
      }
    >
      {rows.map((row, index) => {
        const record = asRecord(row);
        const key = record && typeof record.id === "string" ? record.id : String(index);
        return (
          <div key={key} className={direction === "horizontal" ? "w-36 shrink-0" : "w-full"}>
            <Node spec={spec} id={template} scope={row} onPress={onPress} onChange={onChange} seen={seen} />
          </div>
        );
      })}
    </div>
  );
}
