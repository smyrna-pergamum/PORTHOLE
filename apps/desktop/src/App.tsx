import React, { useEffect } from "react";
import { invoke } from "@tauri-apps/api/core";
import { Sidebar } from "./components/Sidebar";
import { useStore } from "./store/useStore";
import { useAutoConnect } from "./hooks/useAutoConnect";
import { SystemHealthScreen } from "./screens/SystemHealthScreen";
import { ControlDeckScreen }  from "./screens/ControlDeckScreen";
import { RemoteInputScreen }  from "./screens/RemoteInputScreen";
import { DisplayScreen }      from "./screens/DisplayScreen";
import { DeveloperScreen }    from "./screens/DeveloperScreen";
import { AutomationScreen }   from "./screens/AutomationScreen";

function ScreenTitle({ title }: { title: string }) {
  return (
    <div style={{ marginBottom: 20, display: "flex", alignItems: "baseline", gap: 12 }}>
      <h1 style={{ fontSize: 18, fontWeight: 700, color: "var(--neu-text-primary)", letterSpacing: 0.5 }}>{title}</h1>
      <span style={{ fontSize: 10, color: "var(--neu-text-dim)", letterSpacing: 1.5, textTransform: "uppercase" }}>PORTHOLE</span>
    </div>
  );
}

export default function App() {
  const { mode } = useStore();
  useAutoConnect();

  useEffect(() => {
    // Start the Rust agent in the background on app launch.
    invoke("start_agent", { config: { listen_port: 7437 } }).catch((err) => {
      console.warn("start_agent failed:", err);
      // Agent may already be running (e.g. launched externally); ignore error.
    });
  }, []);

  const screens: Record<string, { title: string; el: React.ReactElement }> = {
    "display":       { title: "Display",       el: <DisplayScreen /> },
    "system-health": { title: "System Health", el: <SystemHealthScreen /> },
    "remote-input":  { title: "Remote Input",  el: <RemoteInputScreen /> },
    "control-deck":  { title: "Control Deck",  el: <ControlDeckScreen /> },
    "developer":     { title: "Developer",     el: <DeveloperScreen /> },
    "automation":    { title: "Automation",    el: <AutomationScreen /> },
  };

  const current = screens[mode] ?? screens["system-health"];

  return (
    <div style={{ display: "flex", height: "100vh", overflow: "hidden" }}>
      <Sidebar />
      <main style={{
        flex: 1,
        padding: "24px 28px",
        overflowY: "auto",
        display: "flex",
        flexDirection: "column",
      }}>
        <ScreenTitle title={current.title} />
        {current.el}
      </main>
    </div>
  );
}
