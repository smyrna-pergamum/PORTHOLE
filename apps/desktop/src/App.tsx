import { useState } from "react";
import { invoke } from "@tauri-apps/api/core";

type Mode = "display" | "system-health" | "remote-input" | "control-deck" | "developer" | "automation";

const MODES: { id: Mode; label: string; icon: string }[] = [
  { id: "display",       label: "Display",       icon: "🖥️" },
  { id: "system-health", label: "System Health", icon: "⚡" },
  { id: "remote-input",  label: "Remote Input",  icon: "🖱️" },
  { id: "control-deck",  label: "Control Deck",  icon: "🎛️" },
  { id: "developer",     label: "Developer",     icon: "💻" },
  { id: "automation",    label: "Automation",    icon: "⚙️" },
];

export default function App() {
  const [activeMode, setActiveMode] = useState<Mode>("system-health");
  const [connected, setConnected] = useState(false);
  const [version, setVersion] = useState("");

  async function fetchVersion() {
    const v = await invoke<string>("get_version");
    setVersion(v);
  }

  return (
    <div className="app" style={{ display: "flex", height: "100vh", fontFamily: "system-ui, sans-serif", background: "#0d1f2d", color: "#e0f2f1" }}>
      {/* Sidebar */}
      <aside style={{ width: 200, background: "#061217", borderRight: "1px solid #00c4b430", display: "flex", flexDirection: "column", padding: "16px 0" }}>
        <div style={{ padding: "12px 20px 24px", borderBottom: "1px solid #00c4b420" }}>
          <div style={{ fontSize: 18, fontWeight: 700, letterSpacing: 2, color: "#00c4b4" }}>PORTHOLE</div>
          <div style={{ fontSize: 10, color: "#0077cc", marginTop: 2 }}>v{version || "0.1.0"}</div>
        </div>
        <nav style={{ flex: 1, padding: "12px 0" }}>
          {MODES.map(mode => (
            <button
              key={mode.id}
              onClick={() => setActiveMode(mode.id)}
              style={{
                width: "100%", padding: "10px 20px", textAlign: "left", border: "none", cursor: "pointer",
                background: activeMode === mode.id ? "#00c4b415" : "transparent",
                borderLeft: activeMode === mode.id ? "3px solid #00c4b4" : "3px solid transparent",
                color: activeMode === mode.id ? "#00c4b4" : "#7cb7c5",
                fontSize: 13, fontWeight: activeMode === mode.id ? 600 : 400,
                display: "flex", alignItems: "center", gap: 10, transition: "all 0.15s",
              }}
            >
              <span>{mode.icon}</span>
              <span>{mode.label}</span>
            </button>
          ))}
        </nav>
        {/* Connection status */}
        <div style={{ padding: "16px 20px", borderTop: "1px solid #00c4b420" }}>
          <div style={{ display: "flex", alignItems: "center", gap: 8 }}>
            <div style={{ width: 8, height: 8, borderRadius: "50%", background: connected ? "#28ca41" : "#ff5f57" }}/>
            <span style={{ fontSize: 11, color: connected ? "#28ca41" : "#ff5f57" }}>
              {connected ? "Connected" : "Disconnected"}
            </span>
          </div>
        </div>
      </aside>

      {/* Main content */}
      <main style={{ flex: 1, display: "flex", alignItems: "center", justifyContent: "center" }}>
        <div style={{ textAlign: "center", color: "#00c4b450" }}>
          <div style={{ fontSize: 48, marginBottom: 16 }}>
            {MODES.find(m => m.id === activeMode)?.icon}
          </div>
          <div style={{ fontSize: 20, fontWeight: 600, letterSpacing: 2, color: "#00c4b4" }}>
            {MODES.find(m => m.id === activeMode)?.label}
          </div>
          <div style={{ fontSize: 12, marginTop: 8, color: "#0077cc" }}>
            Connect an Android device to begin
          </div>
        </div>
      </main>
    </div>
  );
}
