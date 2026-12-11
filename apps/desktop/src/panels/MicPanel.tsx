import { useEffect, useState } from "react";
import { invoke } from "@tauri-apps/api/core";
import type { Client, MicInfo } from "../types";
import DevicePicker, { pick } from "./DevicePicker";

const POLL_MS = 150;

function useMicInfo(id: number | null) {
  const [info, setInfo] = useState<MicInfo | null>(null);
  useEffect(() => {
    if (id === null) return;
    let stopped = false;
    const load = () =>
      invoke<MicInfo>("mic_info", { id })
        .then((i) => !stopped && setInfo(i))
        .catch((err) => console.warn("mic_info failed:", err));
    load();
    const timer = window.setInterval(load, POLL_MS);
    return () => {
      stopped = true;
      window.clearInterval(timer);
    };
  }, [id]);
  return info;
}

export default function MicPanel({ clients }: { clients: Client[] }) {
  const [selected, setSelected] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);
  const client = pick(clients, selected);
  const info = useMicInfo(client?.id ?? null);
  const active = client?.mic ?? false;
  const level = active ? Math.min(1, info?.level ?? 0) : 0;
  const cable = info?.outputs.findIndex((o) => o.toLowerCase().includes("cable input")) ?? -1;

  const toggle = async () => {
    if (!client) return;
    setError(null);
    try {
      await invoke("mic_control", { id: client.id, action: active ? "stop" : "start" });
    } catch (err) {
      setError(String(err));
    }
  };

  const chooseOutput = (output: string) => {
    invoke("set_mic_output", { output }).catch((err) => setError(String(err)));
  };
  const output = info?.output ?? "off";
  const onSpeakers = output === "default" || (output !== "off" && Number(output) !== cable);

  return (
    <section className="card">
      <div className="label">
        Telefon mikrofonu <span className="mono">{active ? "açık" : "kapalı"}</span>
      </div>
      <DevicePicker clients={clients} selected={client?.id ?? null} onSelect={setSelected} />

      <div className="meter" aria-label="Ses seviyesi">
        <div className="meter-fill" style={{ width: `${Math.round(level * 100)}%` }} />
      </div>

      <button className={active ? "btn" : "btn primary"} disabled={!client} onClick={toggle}>
        {active ? "Mikrofonu durdur" : "Mikrofonu başlat"}
      </button>

      <div className="label">PC'de çalınacağı çıkış</div>
      <select className="select" value={output} onChange={(e) => chooseOutput(e.target.value)}>
        <option value="off">Kapalı — PC'de çalma (yalnızca seviye)</option>
        <option value="default">Windows varsayılanı (hoparlör)</option>
        {info?.outputs.map((name, i) => (
          <option key={`${i}-${name}`} value={i}>
            {name}
          </option>
        ))}
      </select>
      {error && <p className="note warn">{error}</p>}
      {onSpeakers && (
        <p className="note warn">
          Hoparlörden çalmak, mikrofon hoparlörü duyduğunda ötme/yankı yapar. Kulaklık kullanın ya
          da çıkışı “Kapalı” veya sanal kabloya alın.
        </p>
      )}
      {cable >= 0 ? (
        <p className="note ok">
          Sanal kablo bulundu. Çıkış olarak “{info?.outputs[cable]}” seçerseniz telefon, Zoom /
          Teams / Discord'da “CABLE Output” mikrofonu olarak görünür.
        </p>
      ) : (
        <p className="hint">
          Varsayılan olarak ses PC'de çalınmaz (ötme olmasın diye). Telefonu Zoom / Teams /
          Discord'da mikrofon olarak kullanmak için bir sanal ses kablosu (ör. VB-CABLE) kurun;
          “CABLE Input” otomatik seçilir.
        </p>
      )}
    </section>
  );
}
