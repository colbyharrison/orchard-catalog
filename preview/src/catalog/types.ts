export type Json =
  | string
  | number
  | boolean
  | null
  | Json[]
  | { [key: string]: Json };

export type State = { [key: string]: Json };

export type ActionCall = {
  action: string;
  params?: { [key: string]: Json };
};

export type ElementNode = {
  type: string;
  props?: { [key: string]: Json };
  children?: string[];
  on?: {
    press?: ActionCall | ActionCall[];
    change?: ActionCall | ActionCall[];
  };
};

export type Spec = {
  catalogVersion: number;
  root: string;
  elements: { [id: string]: ElementNode };
};

export type LogKind = "local" | "backend";

export type LogEntry = {
  id: number;
  kind: LogKind;
  title: string;
  detail: string;
  ok: boolean;
};

export type ScreenDef = {
  spec: Spec;
  state: State;
};

export type Scenario = {
  id: string;
  group: string;
  kicker: string;
  title: string;
  summary: string;
  flow: boolean;
  start: string;
  screens: { [id: string]: ScreenDef };
};
