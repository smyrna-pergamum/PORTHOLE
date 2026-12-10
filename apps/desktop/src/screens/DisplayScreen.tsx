import { NeuCard, NeuLabel } from "../components/NeuCard";

export function DisplayScreen() {
  return (
    <NeuCard>
      <NeuLabel>Display</NeuLabel>
      <div style={{ textAlign: "center", padding: "48px 0", color: "var(--neu-text-dim)" }}>
        <svg width={48} height={48} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.2} strokeLinecap="round" strokeLinejoin="round" style={{ opacity: 0.4 }}>
          <rect x="2" y="3" width="20" height="14" rx="2" /><path d="M8 21h8M12 17v4" />
        </svg>
        <div style={{ marginTop: 16, fontSize: 13 }}>Virtual Display</div>
        <div style={{ marginTop: 6, fontSize: 11 }}>Requires Windows IddCx display driver (coming soon)</div>
      </div>
    </NeuCard>
  );
}
