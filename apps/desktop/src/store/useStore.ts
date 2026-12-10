import { create } from "zustand";
import type { ConnState, InputEvent, Mode, SystemSnapshot } from "../types";

interface Store {
  mode: Mode;
  connState: ConnState;
  snapshot: SystemSnapshot | null;
  host: string;
  wsMode: "usb" | "wifi";
  ws: WebSocket | null;
  errorMsg: string;

  setMode(m: Mode): void;
  setHost(h: string): void;
  connect(mode: "usb" | "wifi", host?: string): void;
  disconnect(): void;
  sendEvent(ev: InputEvent): void;
  _onSnapshot(s: SystemSnapshot): void;
  _setState(s: Partial<Store>): void;
}

export const useStore = create<Store>((set, get) => ({
  mode: "system-health",
  connState: "idle",
  snapshot: null,
  host: "",
  wsMode: "usb",
  ws: null,
  errorMsg: "",

  setMode: (m) => set({ mode: m }),
  setHost: (h) => set({ host: h }),

  connect(mode, host) {
    const url =
      mode === "usb"
        ? "ws://127.0.0.1:7437/ws"
        : `ws://${host ?? get().host}:7437/ws`;

    const prev = get().ws;
    if (prev) prev.close();

    set({ connState: "connecting", wsMode: mode, errorMsg: "" });

    const ws = new WebSocket(url);

    ws.onopen = () => set({ connState: "connected", ws });

    ws.onmessage = (ev) => {
      try {
        const data = JSON.parse(ev.data as string) as SystemSnapshot;
        if (data.msg_type === "snapshot") get()._onSnapshot(data);
      } catch { /* non-JSON frame */ }
    };

    ws.onerror = () => set({ connState: "failed", errorMsg: "Connection failed" });

    ws.onclose = () => {
      const st = get().connState;
      if (st !== "idle") set({ connState: "failed", ws: null, errorMsg: "Disconnected" });
    };
  },

  disconnect() {
    get().ws?.close();
    set({ connState: "idle", ws: null, snapshot: null, errorMsg: "" });
  },

  sendEvent(ev) {
    const ws = get().ws;
    if (ws?.readyState === WebSocket.OPEN) {
      ws.send(JSON.stringify(ev));
    }
  },

  _onSnapshot(s) { set({ snapshot: s }); },
  _setState(s) { set(s); },
}));
