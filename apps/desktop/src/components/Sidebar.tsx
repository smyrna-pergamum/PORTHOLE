import type { Mode } from "../types";
import { useStore } from "../store/useStore";

const MODES: { id: Mode; label: string; svg: string }[] = [
  { id: "display",       label: "Display",       svg: "M4 4h16v12H4V4zm6 12v3m-3 0h9M2 4h20" },
  { id: "system-health", label: "System Health", svg: "M3 12l4-4 4 4 4-7 4 7M2 20h20" },
  { id: "remote-input",  label: "Remote Input",  svg: "M12 2a4 4 0 014 4v1h1a2 2 0 012 2v9a2 2 0 01-2 2H7a2 2 0 01-2-2V9a2 2 0 012-2h1V6a4 4 0 014-4zm0 2a2 2 0 00-2 2v1h4V6a2 2 0 00-2-2zm0 7a1 1 0 110 2 1 1 0 010-2z" },
  { id: "control-deck",  label: "Control Deck",  svg: "M12 3v4M8 5l3 3M16 5l-3 3M5 10h14v7a2 2 0 01-2 2H7a2 2 0 01-2-2v-7zm4 3h2m2 0h2" },
  { id: "developer",     label: "Developer",     svg: "M8 9l-4 4 4 4M16 9l4 4-4 4M12 4l-2 16" },
  { id: "automation",    label: "Automation",    svg: "M12 2a10 10 0 100 20A10 10 0 0012 2zm0 6v4l3 3" },
];

function ModeIcon({ path, active }: { path: string; active: boolean }) {
  return (
    <svg width={18} height={18} viewBox="0 0 24 24" fill="none"
      stroke={active ? "var(--neu-accent)" : "var(--neu-text-dim)"}
      strokeWidth={1.8} strokeLinecap="round" strokeLinejoin="round">
      <path d={path} />
    </svg>
  );
}

export function Sidebar() {
  const { mode, connState, setMode, wsMode } = useStore();

  const dot = connState === "connected" ? "#28ca41"
            : connState === "connecting" ? "#ffa726"
            : "#ff5f57";
  const dotLabel = connState === "connected" ? `Connected · ${wsMode === "usb" ? "USB" : "Wi-Fi"}`
                 : connState === "connecting" ? "Connecting…"
                 : "Disconnected";

  return (
    <aside style={{
      width: 192,
      background: "var(--neu-shadow-dark)",
      display: "flex", flexDirection: "column",
      borderRight: "1px solid #ffffff08",
      flexShrink: 0,
    }}>
      {/* Logo */}
      <div style={{ padding: "20px 20px 18px", borderBottom: "1px solid #ffffff0a" }}>
        <div style={{ fontSize: 15, fontWeight: 800, letterSpacing: 3, color: "var(--neu-accent)" }}>
          PORTHOLE
        </div>
        <div style={{ fontSize: 9, color: "var(--neu-text-dim)", marginTop: 2, letterSpacing: 1 }}>
          DESKTOP COMPANION
        </div>
      </div>

      {/* Nav */}
      <nav style={{ flex: 1, padding: "10px 0" }}>
        {MODES.map(m => {
          const active = mode === m.id;
          return (
            <button
              key={m.id}
              onClick={() => setMode(m.id)}
              style={{
                width: "100%",
                display: "flex", alignItems: "center", gap: 10,
                padding: "9px 20px",
                border: "none",
                borderLeft: active ? "2px solid var(--neu-accent)" : "2px solid transparent",
                background: active ? "#00c4b40d" : "transparent",
                color: active ? "var(--neu-accent)" : "var(--neu-text-dim)",
                fontSize: 12, fontWeight: active ? 600 : 400,
                cursor: "pointer",
                transition: "all 0.12s",
                letterSpacing: 0.3,
              }}
            >
              <ModeIcon path={m.svg} active={active} />
              {m.label}
            </button>
          );
        })}
      </nav>

      {/* Status */}
      <div style={{ padding: "14px 20px", borderTop: "1px solid #ffffff0a" }}>
        <div style={{ display: "flex", alignItems: "center", gap: 8 }}>
          <div style={{ width: 7, height: 7, borderRadius: "50%", background: dot, flexShrink: 0,
            boxShadow: connState === "connected" ? `0 0 6px ${dot}` : "none" }} />
          <span style={{ fontSize: 11, color: dot }}>{dotLabel}</span>
        </div>
      </div>
    </aside>
  );
}
