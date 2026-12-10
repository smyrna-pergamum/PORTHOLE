import { NeuButton } from "../components/NeuButton";
import { NeuCard, NeuLabel } from "../components/NeuCard";
import { useStore } from "../store/useStore";

interface DeckButton {
  id: string;
  label: string;
  action: string;
  icon: string;
}

const BUTTONS: DeckButton[] = [
  { id: "prev",       label: "Previous",    action: "media_prev",       icon: "⏮" },
  { id: "play",       label: "Play / Pause",action: "media_play_pause", icon: "⏯" },
  { id: "next",       label: "Next",        action: "media_next",       icon: "⏭" },
  { id: "vol_down",   label: "Vol −",       action: "vol_down",         icon: "🔉" },
  { id: "mute",       label: "Mute",        action: "vol_mute",         icon: "🔇" },
  { id: "vol_up",     label: "Vol +",       action: "vol_up",           icon: "🔊" },
  { id: "screenshot", label: "Screenshot",  action: "screenshot",       icon: "📸" },
  { id: "lock",       label: "Lock",        action: "lock_screen",      icon: "🔒" },
  { id: "terminal",   label: "Terminal",    action: "open_terminal",    icon: "⌨" },
];

export function ControlDeckScreen() {
  const { sendEvent, connState } = useStore();

  function fire(btn: DeckButton) {
    sendEvent({ type: "button_press", id: btn.id, action: btn.action });
  }

  return (
    <NeuCard style={{ display: "flex", flexDirection: "column", gap: 12 }}>
      <NeuLabel>Control Deck</NeuLabel>
      {connState !== "connected" && (
        <div style={{ fontSize: 11, color: "var(--neu-text-dim)", marginBottom: 4 }}>
          Connect to Android to send actions
        </div>
      )}
      <div style={{ display: "grid", gridTemplateColumns: "repeat(3, 1fr)", gap: 12 }}>
        {BUTTONS.map(btn => (
          <NeuButton
            key={btn.id}
            onClick={() => fire(btn)}
            disabled={connState !== "connected"}
            style={{ flexDirection: "column", gap: 6, padding: "18px 8px", fontSize: 11 }}
          >
            <span style={{ fontSize: 22 }}>{btn.icon}</span>
            {btn.label}
          </NeuButton>
        ))}
      </div>
    </NeuCard>
  );
}
