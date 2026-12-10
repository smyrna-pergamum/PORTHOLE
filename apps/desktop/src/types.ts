export interface SystemSnapshot {
  msg_type: "snapshot";
  cpu_usage: number;
  cpu_per_core: number[];
  mem_used_mb: number;
  mem_total_mb: number;
  swap_used_mb: number;
  swap_total_mb: number;
  uptime_secs: number;
  timestamp: number;
}

export type ConnState = "idle" | "connecting" | "connected" | "failed";

export type Mode =
  | "display"
  | "system-health"
  | "remote-input"
  | "control-deck"
  | "developer"
  | "automation";

export interface InputEvent {
  type: "mouse_move" | "mouse_click" | "mouse_scroll" | "key_press" | "button_press";
  x?: number;
  y?: number;
  button?: string;
  double_click?: boolean;
  delta_x?: number;
  delta_y?: number;
  key?: string;
  id?: string;
  action?: string;
}
