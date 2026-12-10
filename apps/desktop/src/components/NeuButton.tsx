import { type CSSProperties, type ReactNode, useState } from "react";

interface Props {
  children: ReactNode;
  onClick?: () => void;
  active?: boolean;
  accent?: boolean;
  style?: CSSProperties;
  disabled?: boolean;
}

export function NeuButton({ children, onClick, active, accent, style, disabled }: Props) {
  const [pressed, setPressed] = useState(false);

  const isDown = pressed || active;

  return (
    <button
      onMouseDown={() => setPressed(true)}
      onMouseUp={() => { setPressed(false); if (!disabled) onClick?.(); }}
      onMouseLeave={() => setPressed(false)}
      disabled={disabled}
      style={{
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        gap: 6,
        padding: "10px 16px",
        borderRadius: "var(--radius-md)",
        border: accent ? `1.5px solid var(--neu-accent)` : "none",
        cursor: disabled ? "not-allowed" : "pointer",
        fontSize: 12,
        fontWeight: 600,
        color: accent ? "var(--neu-accent)" : isDown ? "var(--neu-accent)" : "var(--neu-text-second)",
        background: "var(--neu-surface)",
        boxShadow: isDown
          ? `inset -6px -6px 12px var(--neu-shadow-light), inset 6px 6px 12px var(--neu-shadow-dark)`
          : `-6px -6px 12px var(--neu-shadow-light), 6px 6px 12px var(--neu-shadow-dark)`,
        transition: "box-shadow 0.1s, color 0.1s",
        opacity: disabled ? 0.4 : 1,
        ...style,
      }}
    >
      {children}
    </button>
  );
}
