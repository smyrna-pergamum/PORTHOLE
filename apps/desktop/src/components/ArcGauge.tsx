interface Props {
  value: number;   // 0–100
  label: string;
  sub?: string;
  size?: number;
  color?: string;
}

export function ArcGauge({ value, label, sub, size = 120, color = "var(--neu-accent)" }: Props) {
  const r = (size - 20) / 2;
  const cx = size / 2;
  const cy = size / 2;
  const startAngle = -220;
  const endAngle   = 40;
  const sweep      = endAngle - startAngle;
  const fillSweep  = (value / 100) * sweep;

  function polar(angle: number, radius = r) {
    const rad = (angle * Math.PI) / 180;
    return { x: cx + radius * Math.cos(rad), y: cy + radius * Math.sin(rad) };
  }

  function arc(a1: number, a2: number, rad: number) {
    const s = polar(a1, rad);
    const e = polar(a2, rad);
    const large = a2 - a1 > 180 ? 1 : 0;
    return `M ${s.x} ${s.y} A ${rad} ${rad} 0 ${large} 1 ${e.x} ${e.y}`;
  }

  return (
    <div style={{ display: "flex", flexDirection: "column", alignItems: "center", gap: 4 }}>
      <svg width={size} height={size} viewBox={`0 0 ${size} ${size}`}>
        {/* Track */}
        <path d={arc(startAngle, endAngle, r)} fill="none" stroke="var(--neu-shadow-dark)" strokeWidth={8} strokeLinecap="round" />
        {/* Fill */}
        <path d={arc(startAngle, startAngle + fillSweep, r)} fill="none" stroke={color} strokeWidth={8} strokeLinecap="round" />
        {/* Value */}
        <text x={cx} y={cy - 2} textAnchor="middle" dominantBaseline="middle" fill="var(--neu-text-primary)" fontSize={18} fontWeight={700}>{Math.round(value)}%</text>
        {sub && <text x={cx} y={cy + 16} textAnchor="middle" fill="var(--neu-text-dim)" fontSize={9}>{sub}</text>}
      </svg>
      <div style={{ fontSize: 11, fontWeight: 600, color: "var(--neu-text-second)", letterSpacing: 1 }}>{label}</div>
    </div>
  );
}
