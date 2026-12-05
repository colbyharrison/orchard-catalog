import { useEffect, useRef, useState } from "react";
import { createHandlers, type LogDraft } from "@/catalog/actions";
import { CLIENT_CATALOG } from "@/catalog/contract";
import { scenarios, type Demo } from "@/catalog/fixtures";
import { unknownTypes } from "@/catalog/known";
import { CatalogView } from "@/catalog/renderer";
import { catalogServer, type PageRequest, type PageResponse } from "@/catalog/server";
import { asRecord, cloneState, resolveParams } from "@/catalog/state";
import type { ActionCall, Json, LogEntry, Spec, State } from "@/catalog/types";

type Frame = { id: number; page: string; spec: Spec; state: State };

type Exchange = {
  request: PageRequest;
  response: PageResponse | { error: string } | null;
};

function isInput(value: Json): boolean {
  if (value == null || typeof value !== "object" || Array.isArray(value)) return false;
  const keys = Object.keys(value);
  return keys.length === 1 && keys[0] === "$input" && value.$input === true;
}

function withInput(calls: ActionCall[], input: string): ActionCall[] {
  return calls.map((call) => {
    if (!call.params) return call;
    const params: { [key: string]: Json } = {};
    for (const [key, value] of Object.entries(call.params)) params[key] = isInput(value) ? input : value;
    return { ...call, params };
  });
}

function isSpec(value: Json | undefined): value is Spec {
  if (value == null || typeof value !== "object" || Array.isArray(value)) return false;
  const elements = value.elements;
  return (
    typeof value.catalogVersion === "number" &&
    typeof value.root === "string" &&
    elements != null &&
    typeof elements === "object" &&
    !Array.isArray(elements)
  );
}

function pretty(value: Json) {
  return JSON.stringify(value, null, 2);
}

export function Orchard() {
  const [scenarioId, setScenarioId] = useState(scenarios[0]?.id ?? "stand");
  const scenario = scenarios.find((item) => item.id === scenarioId) ?? scenarios[0];
  const [frames, setFrames] = useState<Frame[]>([]);
  const [log, setLog] = useState<LogEntry[]>([]);
  const [failArmed, setFailArmed] = useState(false);
  const [pending, setPending] = useState<string | null>(scenario?.start ?? null);
  const [exchange, setExchange] = useState<Exchange | null>(null);
  const framesRef = useRef(frames);
  const failRef = useRef(failArmed);
  const logId = useRef(1);
  const frameSeq = useRef(1);
  const session = useRef(0);
  const requestSeq = useRef(0);
  framesRef.current = frames;
  failRef.current = failArmed;

  function pushLog(entry: LogDraft) {
    const id = logId.current++;
    setLog((current) => [{ id, ...entry }, ...current].slice(0, 12));
  }

  function commit(next: Frame[]) {
    framesRef.current = next;
    setFrames(next);
  }

  async function ask(request: PageRequest, generation: number): Promise<PageResponse | null> {
    const ticket = ++requestSeq.current;
    const fail = failRef.current;
    if (fail) {
      failRef.current = false;
      setFailArmed(false);
    }
    setPending(request.page);
    setExchange({ request, response: null });
    try {
      const response = await catalogServer.request(request, fail);
      if (ticket !== requestSeq.current || generation !== session.current) return null;
      setPending(null);
      setExchange({ request, response });
      const kept = response.state == null ? " · state kept" : "";
      pushLog({
        kind: "backend",
        ok: true,
        title: "server.request",
        detail: `${request.page} · spec catalog ${response.spec.catalogVersion}${kept}`,
      });
      return response;
    } catch (error) {
      if (ticket !== requestSeq.current || generation !== session.current) return null;
      const message = error instanceof Error ? error.message : "rejected";
      setPending(null);
      setExchange({ request, response: { error: message } });
      pushLog({ kind: "backend", ok: false, title: "server.request", detail: `${request.page} · ${message}` });
      return null;
    }
  }

  async function load(demo: Demo, generation: number) {
    frameSeq.current = 1;
    const response = await ask({ catalog: CLIENT_CATALOG, page: demo.start }, generation);
    if (!response?.state || generation !== session.current) return;
    commit([{ id: 1, page: demo.start, spec: response.spec, state: cloneState(response.state) }]);
  }

  useEffect(() => {
    const demo = scenarios.find((item) => item.id === scenarioId) ?? scenarios[0];
    if (!demo) return;
    void load(demo, session.current);
  }, [scenarioId]);

  if (!scenario) return null;
  const top = frames[frames.length - 1];
  const skipped = top ? unknownTypes(top.spec) : [];
  const responseRecord = exchange?.response ? asRecord(exchange.response as Json) : null;
  const responseSpec = responseRecord && isSpec(responseRecord.spec) ? responseRecord.spec.catalogVersion : null;

  function show(id: string) {
    const next = scenarios.find((item) => item.id === id);
    if (!next || next.id === scenario.id) return;
    session.current += 1;
    requestSeq.current += 1;
    frameSeq.current = 1;
    commit([]);
    setLog([]);
    setScenarioId(next.id);
  }

  function reset() {
    session.current += 1;
    requestSeq.current += 1;
    frameSeq.current = 1;
    commit([]);
    setLog([]);
    void load(scenario, session.current);
  }

  function hostFor(frameId: number, generation: number) {
    return {
      scope: scenario.id,
      read: () => {
        const current = framesRef.current;
        if (scenario.flow) return current[current.length - 1]?.state ?? {};
        return current.find((frame) => frame.id === frameId)?.state ?? {};
      },
      write: (mutate: (draft: State) => void) => {
        if (generation !== session.current) return;
        const current = framesRef.current;
        const source = scenario.flow ? current[current.length - 1] : current.find((frame) => frame.id === frameId);
        if (!source) return;
        const draft = cloneState(source.state);
        mutate(draft);
        const next = scenario.flow
          ? current.map((frame) => ({ ...frame, state: draft }))
          : current.map((frame) => (frame.id === frameId ? { ...frame, state: draft } : frame));
        commit(next);
      },
      log: (entry: LogDraft) => {
        if (generation !== session.current) return;
        pushLog(entry);
      },
      consumeFailure: () => {
        if (!failRef.current) return false;
        failRef.current = false;
        setFailArmed(false);
        return true;
      },
      navigate: async (params: { [key: string]: Json }) => {
        if (generation !== session.current) return;
        const page = typeof params.screen === "string" ? params.screen : "";
        if (!page) {
          pushLog({ kind: "local", ok: false, title: "navigate", detail: "missing page" });
          return;
        }
        const args: { [key: string]: Json } = {};
        for (const [key, value] of Object.entries(params)) {
          if (key !== "screen") args[key] = value;
        }
        const request: PageRequest = { catalog: CLIENT_CATALOG, page };
        if (scenario.flow) request.keepState = true;
        else if (Object.keys(args).length > 0) request.args = args;
        const response = await ask(request, generation);
        if (!response || generation !== session.current) return;
        const current = framesRef.current;
        const latest = current[current.length - 1];
        const state = scenario.flow ? cloneState(latest?.state ?? {}) : cloneState(response.state ?? {});
        const frame = { id: ++frameSeq.current, page, spec: response.spec, state };
        const next = scenario.flow ? [...current.map((item) => ({ ...item, state })), frame] : [...current, frame];
        commit(next);
        pushLog({ kind: "local", ok: true, title: "navigate", detail: page });
      },
      back: () => {
        if (generation !== session.current) return;
        requestSeq.current += 1;
        setPending(null);
        const current = framesRef.current;
        if (current.length <= 1) {
          pushLog({ kind: "local", ok: false, title: "back", detail: "already at the root" });
          return;
        }
        const next = current.slice(0, -1);
        commit(next);
        pushLog({ kind: "local", ok: true, title: "back", detail: `${next[next.length - 1]?.page ?? ""} · no request` });
      },
    };
  }

  async function run(frameId: number, calls: ActionCall[], scope: Json) {
    const generation = session.current;
    const handlers = createHandlers(hostFor(frameId, generation));
    for (const call of calls) {
      if (generation !== session.current) return;
      const handler = handlers[call.action];
      if (!handler) {
        pushLog({ kind: "local", ok: false, title: call.action, detail: "not in this catalog" });
        return;
      }
      await handler(resolveParams(call.params, scope));
    }
  }

  let previousGroup = "";

  return (
    <main className="mx-auto min-h-screen max-w-6xl px-4 py-6 sm:px-6 sm:py-10">
      <header className="mb-6 max-w-xl">
        <p className="text-sm font-medium text-leaf">Catalog 4</p>
        <h1 className="font-display text-4xl leading-tight text-ink sm:text-5xl">Orchard</h1>
        <p className="mt-2 max-w-md text-base leading-6 text-muted">
          The request names the catalog this client speaks, the page, and the arguments that page fills in. keepState means the host already has the data.
        </p>
      </header>

      <div className="grid items-start gap-6 lg:grid-cols-[16rem_minmax(0,24rem)_minmax(0,22rem)] lg:justify-center">
        <nav className="order-1 flex min-w-0 gap-2 overflow-x-auto lg:order-none lg:col-start-1 lg:flex-col lg:overflow-visible">
          {scenarios.map((item) => {
            const selected = item.id === scenario.id;
            const label = item.group !== previousGroup;
            previousGroup = item.group;
            return (
              <div key={item.id} className="contents">
                {label ? (
                  <p className="shrink-0 self-center px-1 text-xs font-medium text-muted lg:w-full lg:self-auto lg:px-1 lg:pt-3">
                    {item.group}
                  </p>
                ) : null}
                <button
                  type="button"
                  onClick={() => show(item.id)}
                  className={[
                    "min-h-11 shrink-0 rounded-card border px-4 py-3 text-left lg:w-full",
                    selected ? "border-ink bg-ink text-surface" : "border-line bg-surface text-ink",
                  ].join(" ")}
                >
                  <span className={`block text-xs ${selected ? "text-line" : "text-muted"}`}>{item.kicker}</span>
                  <span className="mt-1 block font-medium">{item.title}</span>
                </button>
              </div>
            );
          })}
        </nav>

        <section className="order-3 min-w-0 rounded-card border border-line bg-surface p-5 shadow-sm lg:order-none lg:col-start-2 lg:sticky lg:top-6">
          <div className="mb-4 flex items-start justify-between gap-3">
            <div className="min-w-0">
              <p className="text-sm leading-5 text-muted">{scenario.summary}</p>
              <p className="mt-2 font-mono text-xs text-ink">
                catalog {CLIENT_CATALOG} · page {pending ?? top?.page ?? scenario.start}
              </p>
              {skipped.length > 0 ? (
                <p className="mt-2 text-sm text-accent">Skipped primitive: {skipped.join(", ")}</p>
              ) : null}
              {top ? <p className="mt-2 text-xs text-muted">{frames.map((frame) => frame.page).join(" / ")}</p> : null}
            </div>
            <button type="button" onClick={reset} className="min-h-11 shrink-0 rounded-full px-3 text-sm font-medium text-leaf">
              Reset
            </button>
          </div>
          {top ? (
            <CatalogView
              spec={top.spec}
              scope={top.state}
              onPress={(calls, scope) => void run(top.id, calls, scope)}
              onChange={(calls, scope, input) => void run(top.id, withInput(calls, input), scope)}
            />
          ) : (
            <p className="text-sm leading-6 text-muted">
              {exchange?.response && "error" in exchange.response
                ? "The server class did not return a spec."
                : "Waiting for the spec."}
            </p>
          )}
        </section>

        <aside className="order-2 min-w-0 rounded-card border border-line bg-bg p-4 lg:order-none lg:col-start-3">
          <h2 className="font-medium text-ink">server.request</h2>
          <p className="mt-1 text-xs leading-5 text-muted">
            Arguments are copied only onto fields the page already has. keepState returns a spec and no state.
          </p>
          {exchange ? (
            <div className="mt-3">
              <p className="text-xs font-medium text-muted">Request</p>
              <pre className="mt-1 max-h-48 overflow-auto whitespace-pre-wrap break-all font-mono text-xs leading-5 text-ink">
                {pretty(exchange.request)}
              </pre>
              <p className={`mt-3 text-xs font-medium ${exchange.response && "error" in exchange.response ? "text-accent" : "text-leaf"}`}>
                {exchange.response == null
                  ? "Waiting"
                  : "error" in exchange.response
                    ? "Error"
                    : `Response · spec catalog ${responseSpec ?? ""}`}
              </p>
              <pre className="mt-1 max-h-64 overflow-auto whitespace-pre-wrap break-all font-mono text-xs leading-5 text-ink">
                {exchange.response == null ? "…" : pretty(exchange.response)}
              </pre>
            </div>
          ) : (
            <p className="mt-3 text-sm leading-5 text-muted">Nothing has been asked yet.</p>
          )}

          <div className="mt-6 mb-3 flex items-center justify-between gap-3">
            <h2 className="font-medium text-ink">What ran</h2>
            <label className="flex min-h-11 items-center gap-2 text-sm text-ink">
              <input
                type="checkbox"
                checked={failArmed}
                onChange={(event) => {
                  failRef.current = event.target.checked;
                  setFailArmed(event.target.checked);
                }}
                className="size-4 accent-accent"
              />
              Fail next request
            </label>
          </div>
          {log.length === 0 ? (
            <p className="text-sm leading-5 text-muted">
              A page load asks the server class. A quantity change does not. Back uses the spec already on the stack.
            </p>
          ) : (
            <ol className="flex flex-col gap-3">
              {log.map((entry) => (
                <li key={entry.id} className="border-t border-line pt-3 first:border-t-0 first:pt-0">
                  <p className={entry.kind === "backend" ? (entry.ok ? "text-sm text-leaf" : "text-sm text-accent") : "text-sm text-ink"}>
                    {entry.kind === "backend" ? "Server" : "Local"} · {entry.title}
                  </p>
                  <p className="text-sm leading-5 text-muted">{entry.detail}</p>
                </li>
              ))}
            </ol>
          )}
        </aside>
      </div>
    </main>
  );
}
