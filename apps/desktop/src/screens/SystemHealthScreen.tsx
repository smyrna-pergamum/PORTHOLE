import { ArcGauge } from "../components/ArcGauge";
import { NeuCard, NeuLabel } from "../components/NeuCard";
import { ConnectionPanel } from "../components/ConnectionPanel";
import { useStore } from "../store/useStore";

function formatUptime(secs: number): string {
  const d = Math.floor(secs / 86400);
  const h = Math.floor((secs % 86400) / 3600);
  const m = Math.floor((secs % 3600) / 60);
  const parts = [];
  if (d) parts.push(`${d}d`);
  if (h) parts.push(`${h}h`);
  parts.push(`${m}m`);
  return parts.join(" ");
}

function StatRow({ label, value, unit = "" }: { label: string; value: string | number; unit?: string }) {
  return (
    <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", padding: "7px 0", borderBottom: "1px solid #ffffff05" }}>
      <span style={{ color: "var(--neu-text-dim)", fontSize: 11 }}>{label}</span>
      <span style={{ color: "var(--neu-text-primary)", fontSize: 12, fontWeight: 600 }}>
        {value}<span style={{ color: "var(--neu-text-dim)", fontWeight: 400, fontSize: 10 }}> {unit}</span>
      </span>
    </div>
  );
}

function CoreBar({ usage, i }: { usage: number; i: number }) {
  return (
    <div style={{ display: "flex", flexDirection: "column", alignItems: "center", gap: 4 }}>
      <div style={{ position: "relative", width: 10, height: 50, background: "var(--neu-pressed)", borderRadius: 5, overflow: "hidden" }}>
        <div style={{
          position: "absolute", bottom: 0, width: "100%",
          height: `${usage}%`,
          background: usage > 80 ? "#ff5f57" : usage > 50 ? "#ffa726" : "var(--neu-accent)",
          borderRadius: 5,
          transition: "height 0.3s ease",
        }} />
      </div>
      <span style={{ fontSize: 8, color: "var(--neu-text-dim)" }}>C{i}</span>
    </div>
  );
}

export function SystemHealthScreen() {
  const { snapshot, connState } = useStore();

  if (connState !== "connected" || !snapshot) {
    return (
      <div style={{ display: "flex", flexDirection: "column", gap: 16 }}>
        <ConnectionPanel />
        <div style={{ textAlign: "center", color: "var(--neu-text-dim)", fontSize: 12, marginTop: 32 }}>
          Waiting for agent connection…
        </div>
      </div>
    );
  }

  const { cpu_usage, cpu_per_core, mem_used_mb, mem_total_mb, swap_used_mb, swap_total_mb, uptime_secs } = snapshot;
  const memPct = mem_total_mb > 0 ? (mem_used_mb / mem_total_mb) * 100 : 0;
  const swapPct = swap_total_mb > 0 ? (swap_used_mb / swap_total_mb) * 100 : 0;

  return (
    <div style={{ display: "flex", flexDirection: "column", gap: 16 }}>
      <ConnectionPanel />

      {/* Gauges */}
      <div style={{ display: "flex", gap: 16 }}>
        <NeuCard style={{ flex: 1, display: "flex", justifyContent: "center" }}>
          <ArcGauge value={cpu_usage} label="CPU" sub={`${cpu_per_core.length} cores`} />
        </NeuCard>
        <NeuCard style={{ flex: 1, display: "flex", justifyContent: "center" }}>
          <ArcGauge value={memPct} label="RAM" sub={`${(mem_used_mb / 1024).toFixed(1)} / ${(mem_total_mb / 1024).toFixed(1)} GB`} color="#7c6fe0" />
        </NeuCard>
        <NeuCard style={{ flex: 1, display: "flex", justifyContent: "center" }}>
          <ArcGauge value={swapPct} label="Swap" sub={`${(swap_used_mb / 1024).toFixed(1)} GB used`} color="#ffa726" />
        </NeuCard>
      </div>

      {/* Stats + cores */}
      <div style={{ display: "flex", gap: 16 }}>
        <NeuCard style={{ flex: 1 }}>
          <NeuLabel>System Stats</NeuLabel>
          <StatRow label="CPU Usage" value={cpu_usage.toFixed(1)} unit="%" />
          <StatRow label="RAM Used" value={(mem_used_mb / 1024).toFixed(2)} unit="GB" />
          <StatRow label="RAM Total" value={(mem_total_mb / 1024).toFixed(2)} unit="GB" />
          <StatRow label="Swap Used" value={(swap_used_mb / 1024).toFixed(2)} unit="GB" />
          <StatRow label="Uptime" value={formatUptime(uptime_secs)} />
        </NeuCard>

        <NeuCard style={{ flex: 1 }}>
          <NeuLabel>Per-Core Usage</NeuLabel>
          <div style={{ display: "flex", gap: 8, alignItems: "flex-end", flexWrap: "wrap", paddingTop: 8 }}>
            {cpu_per_core.map((u, i) => <CoreBar key={i} usage={u} i={i} />)}
          </div>
        </NeuCard>
      </div>
    </div>
  );
}
