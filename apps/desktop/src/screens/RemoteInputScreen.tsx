import { useRef } from "react";
import { NeuButton } from "../components/NeuButton";
import { NeuCard, NeuLabel } from "../components/NeuCard";
import { useStore } from "../store/useStore";

export function RemoteInputScreen() {
  const { sendEvent, connState } = useStore();
  const lastPos = useRef<{ x: number; y: number } | null>(null);
  const disabled = connState !== "connected";

  function handlePointerMove(e: React.PointerEvent<HTMLDivElement>) {
    if (!(e.buttons & 1)) { lastPos.current = null; return; }
    const pos = { x: e.clientX, y: e.clientY };
    if (lastPos.current) {
      const dx = pos.x - lastPos.current.x;
      const dy = pos.y - lastPos.current.y;
      if (dx !== 0 || dy !== 0) sendEvent({ type: "mouse_move", x: dx, y: dy });
    }
    lastPos.current = pos;
  }

  function handleClick(e: React.MouseEvent) {
    if (e.detail === 2) sendEvent({ type: "mouse_click", button: "left", double_click: true });
    else sendEvent({ type: "mouse_click", button: "left", double_click: false });
  }

  function handleWheel(e: React.WheelEvent) {
    sendEvent({ type: "mouse_scroll", delta_x: e.deltaX / 100, delta_y: e.deltaY / 100 });
  }

  return (
    <NeuCard style={{ display: "flex", flexDirection: "column", gap: 12 }}>
      <NeuLabel>Remote Touchpad</NeuLabel>

      {/* Touchpad */}
      <div
        onPointerMove={handlePointerMove}
        onClick={!disabled ? handleClick : undefined}
        onWheel={!disabled ? handleWheel : undefined}
        style={{
          height: 240,
          borderRadius: "var(--radius-lg)",
          background: "var(--neu-pressed)",
          boxShadow: "inset -6px -6px 12px var(--neu-shadow-light), inset 6px 6px 12px var(--neu-shadow-dark)",
          display: "flex", alignItems: "center", justifyContent: "center",
          cursor: disabled ? "not-allowed" : "crosshair",
          position: "relative",
          touchAction: "none",
        }}
      >
        {disabled
          ? <span style={{ color: "var(--neu-text-dim)", fontSize: 12 }}>Not connected</span>
          : <span style={{ color: "var(--neu-text-dim)", fontSize: 11 }}>Drag to move · Click · Scroll</span>
        }
      </div>

      {/* Buttons */}
      <div style={{ display: "flex", gap: 10 }}>
        <NeuButton style={{ flex: 1 }} disabled={disabled} onClick={() => sendEvent({ type: "mouse_click", button: "left",   double_click: false })}>Left</NeuButton>
        <NeuButton style={{ flex: 1 }} disabled={disabled} onClick={() => sendEvent({ type: "mouse_scroll", delta_y: -3 })}>Scroll ↑</NeuButton>
        <NeuButton style={{ flex: 1 }} disabled={disabled} onClick={() => sendEvent({ type: "mouse_scroll", delta_y:  3 })}>Scroll ↓</NeuButton>
        <NeuButton style={{ flex: 1 }} disabled={disabled} onClick={() => sendEvent({ type: "mouse_click", button: "right",  double_click: false })}>Right</NeuButton>
      </div>
    </NeuCard>
  );
}
