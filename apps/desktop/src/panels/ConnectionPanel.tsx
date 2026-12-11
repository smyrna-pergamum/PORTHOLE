import { useCallback, useState } from "react";
import { invoke } from "@tauri-apps/api/core";
import type { Client, Pairing, Transport } from "../types";

const TRANSPORTS: { id: Transport; label: string }[] = [
  { id: "wifi", label: "Wi-Fi" },
  { id: "usb", label: "USB" },
  { id: "bluetooth", label: "Bluetooth" },
];

const VIA_LABEL: Record<Transport, string> = { wifi: "Wi-Fi", usb: "USB", bluetooth: "Bluetooth" };

function roles(c: Client): string[] {
  const list: string[] = [];
  if (c.streaming) list.push("EKRAN");
  if (c.input) list.push("FARE / KLAVYE");
  if (c.camera) list.push(c.camera === "front" ? "ÖN KAMERA" : "ARKA KAMERA");
  if (c.mic) list.push("MİKROFON");
  return list.length ? list : ["KONTROL"];
}

function since(unix: number): string {
  const secs = Math.max(0, Math.floor(Date.now() / 1000) - unix);
  if (secs < 60) return `${secs} sn`;
  if (secs < 3600) return `${Math.floor(secs / 60)} dk`;
  return `${Math.floor(secs / 3600)} sa ${Math.floor((secs % 3600) / 60)} dk`;
}

interface Props {
  clients: Client[];
  onReset: (redo: () => Promise<void>) => void;
}

export default function ConnectionPanel({ clients, onReset }: Props) {
  const [transport, setTransport] = useState<Transport | null>(null);
  const [pairing, setPairing] = useState<Pairing | null>(null);
  const [busy, setBusy] = useState(false);

  const makeQr = useCallback(async (t: Transport) => {
    setTransport(t);
    setBusy(true);
    try {
      setPairing(await invoke<Pairing>("pairing_qr", { transport: t }));
    } catch (err) {
      setPairing({ transport: t, ok: false, message: String(err), url: null, qr_svg: null });
    } finally {
      setBusy(false);
    }
  }, []);

  return (
    <>
      <section className="card">
        <div className="label">Bağlantı türü</div>
        <div className="segmented">
          {TRANSPORTS.map((t) => (
            <button
              key={t.id}
              className={transport === t.id ? "active" : ""}
              onClick={() => makeQr(t.id)}
              disabled={busy}
            >
              {t.label}
            </button>
          ))}
        </div>

        <div className="qr-area">
          {busy && <p className="muted">Hazırlanıyor…</p>}
          {!busy && !pairing && (
            <p className="muted center">QR kodu oluşturmak için bir bağlantı türü seçin.</p>
          )}
          {!busy && pairing?.qr_svg && (
            <div className="qr" dangerouslySetInnerHTML={{ __html: pairing.qr_svg }} />
          )}
        </div>
        {!busy && pairing && (
          <p className={`note ${pairing.ok ? "ok" : "warn"}`}>{pairing.message}</p>
        )}
        <p className="hint">
          Telefonda PORTHOLE → Home → <b>QR ile bağlan</b> ile bu kodu okutun.
        </p>
      </section>

      <section className="card">
        <div className="label">
          Bağlı cihazlar <span className="mono">{clients.length}</span>
        </div>
        {clients.length === 0 && <p className="muted">Henüz bağlı telefon yok.</p>}
        {clients.map((c) => (
          <div className="client" key={c.id}>
            <span className="dot dot-live" />
            <div className="grow">
              <div className="strong">{c.device}</div>
              <div className="mono muted">
                {VIA_LABEL[c.via] ?? c.via} · {c.addr}
              </div>
            </div>
            <div className="right">
              <div className="badges">
                {roles(c).map((r) => (
                  <span className="badge" key={r}>
                    {r}
                  </span>
                ))}
              </div>
              <div className="mono muted">{since(c.connected_at)}</div>
            </div>
          </div>
        ))}
        <button
          className="link"
          onClick={() => onReset(async () => (transport ? makeQr(transport) : undefined))}
        >
          Eşleşmeyi sıfırla
        </button>
      </section>
    </>
  );
}
