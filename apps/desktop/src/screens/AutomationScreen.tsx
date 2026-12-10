import { NeuCard, NeuLabel } from "../components/NeuCard";

export function AutomationScreen() {
  return (
    <NeuCard>
      <NeuLabel>Automation</NeuLabel>
      <div style={{ textAlign: "center", padding: "48px 0", color: "var(--neu-text-dim)" }}>
        <svg width={48} height={48} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.2} strokeLinecap="round" strokeLinejoin="round" style={{ opacity: 0.4 }}>
          <circle cx="12" cy="12" r="10" /><path d="M12 6v6l4 2" />
        </svg>
        <div style={{ marginTop: 16, fontSize: 13 }}>Automation Rules</div>
        <div style={{ marginTop: 6, fontSize: 11 }}>Trigger desktop actions from your phone (coming soon)</div>
      </div>
    </NeuCard>
  );
}
