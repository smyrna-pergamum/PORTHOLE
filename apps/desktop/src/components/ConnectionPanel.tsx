import { useState } from "react";
import { useStore } from "../store/useStore";
import { NeuButton } from "./NeuButton";
import { NeuCard, NeuLabel } from "./NeuCard";

export function ConnectionPanel() {
  const { connState, connect, disconnect, errorMsg, host, setHost, wsMode } = useStore();
  const [wifiHost, setWifiHost] = useState(host);

  if (connState === "connected") {
    return (
      <NeuCard style={{ display: "flex", alignItems: "center", justifyContent: "space-between", padding: "10px 16px" }}>
        <span style={{ fontSize: 11, color: "var(--neu-accent)" }}>
          Connected via {wsMode === "usb" ? "USB (ADB)" : `Wi-Fi · ${host}`}
        </span>
        <NeuButton onClick={disconnect} style={{ padding: "6px 14px", fontSize: 11 }}>Disconnect</NeuButton>
      </NeuCard>
    );
  }

  return (
    <NeuCard style={{ display: "flex", flexDirection: "column", gap: 12 }}>
      <NeuLabel>Connect to Agent</NeuLabel>

      {errorMsg && (
        <div style={{ fontSize: 11, color: "#ff5f57", background: "#ff5f5712", borderRadius: "var(--radius-sm)", padding: "6px 10px" }}>
          {errorMsg}
        </div>
      )}

      <div style={{ display: "flex", gap: 10 }}>
        <NeuButton
          accent={wsMode === "usb"}
          onClick={() => connect("usb")}
          disabled={connState === "connecting"}
          style={{ flex: 1 }}
        >
          <UsbIcon /> USB
        </NeuButton>

        <div style={{ flex: 2, display: "flex", gap: 8 }}>
          <input
            value={wifiHost}
            onChange={e => { setWifiHost(e.target.value); setHost(e.target.value); }}
            placeholder="192.168.1.x"
            style={{
              flex: 1, background: "var(--neu-pressed)", border: "none",
              borderRadius: "var(--radius-sm)", padding: "0 10px",
              color: "var(--neu-text-primary)", fontSize: 12,
              outline: "none",
              boxShadow: "inset -3px -3px 6px var(--neu-shadow-light), inset 3px 3px 6px var(--neu-shadow-dark)",
            }}
          />
          <NeuButton
            accent={wsMode === "wifi"}
            onClick={() => connect("wifi", wifiHost)}
            disabled={connState === "connecting" || !wifiHost}
          >
            <WifiIcon /> Wi-Fi
          </NeuButton>
        </div>
      </div>

      {connState === "connecting" && (
        <div style={{ fontSize: 11, color: "var(--neu-text-dim)", textAlign: "center" }}>Connecting…</div>
      )}
    </NeuCard>
  );
}

function UsbIcon() {
  return (
    <svg width={14} height={14} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={2} strokeLinecap="round" strokeLinejoin="round">
      <path d="M12 2v8M8 6l4-4 4 4M5 14h14v4a2 2 0 01-2 2H7a2 2 0 01-2-2v-4z" />
    </svg>
  );
}

function WifiIcon() {
  return (
    <svg width={14} height={14} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={2} strokeLinecap="round" strokeLinejoin="round">
      <path d="M5 12.55a11 11 0 0114.08 0M1.42 9a16 16 0 0121.16 0M8.53 16.11a6 6 0 016.95 0M12 20h.01" />
    </svg>
  );
}
