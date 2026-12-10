import { useStore } from "../store/useStore";
import { NeuCard, NeuLabel } from "../components/NeuCard";

export function DeveloperScreen() {
  const { snapshot, connState } = useStore();

  return (
    <NeuCard style={{ display: "flex", flexDirection: "column", gap: 12 }}>
      <NeuLabel>Developer — Raw Snapshot</NeuLabel>
      <div style={{
        fontFamily: "monospace", fontSize: 11,
        background: "var(--neu-pressed)",
        borderRadius: "var(--radius-sm)",
        padding: 12, overflowX: "auto",
        color: "var(--neu-text-second)",
        maxHeight: 320, overflowY: "auto",
        boxShadow: "inset -4px -4px 8px var(--neu-shadow-light), inset 4px 4px 8px var(--neu-shadow-dark)",
      }}>
        {connState !== "connected" || !snapshot
          ? <span style={{ color: "var(--neu-text-dim)" }}>// No snapshot — connect first</span>
          : <pre>{JSON.stringify(snapshot, null, 2)}</pre>
        }
      </div>
      <div style={{ fontSize: 10, color: "var(--neu-text-dim)" }}>
        Agent WebSocket: ws://127.0.0.1:7437/ws  ·  Updates every 1 s
      </div>
    </NeuCard>
  );
}
