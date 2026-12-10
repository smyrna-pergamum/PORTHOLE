import type { CSSProperties, ReactNode } from "react";

interface Props {
  children: ReactNode;
  style?: CSSProperties;
  className?: string;
  onClick?: () => void;
}

export function NeuCard({ children, style, className = "", onClick }: Props) {
  return (
    <div
      className={`neu-raised ${className}`}
      onClick={onClick}
      style={{ padding: "16px", ...style }}
    >
      {children}
    </div>
  );
}

export function NeuLabel({ children, style }: { children: ReactNode; style?: CSSProperties }) {
  return (
    <div style={{ fontSize: 10, fontWeight: 700, letterSpacing: 1.5, textTransform: "uppercase", color: "var(--neu-text-dim)", marginBottom: 8, ...style }}>
      {children}
    </div>
  );
}
