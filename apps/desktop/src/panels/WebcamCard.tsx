import { useEffect, useState } from "react";
import { invoke } from "@tauri-apps/api/core";
import type { WebcamStatus } from "../types";

const REFRESH_MS = 3000;

/** PORTHOLE Camera: the phone camera as a webcam for Teams, Zoom, OBS and the browser. */
export default function WebcamCard({ streaming }: { streaming: boolean }) {
  const [status, setStatus] = useState<WebcamStatus | null>(null);
  const [installing, setInstalling] = useState(false);
  const [result, setResult] = useState<{ ok: boolean; text: string } | null>(null);

  useEffect(() => {
    let stopped = false;
    const refresh = () =>
      invoke<WebcamStatus>("webcam_status")
        .then((s) => !stopped && setStatus(s))
        .catch((err) => console.warn("webcam_status failed:", err));
    refresh();
    const timer = window.setInterval(refresh, REFRESH_MS);
    return () => {
      stopped = true;
      window.clearInterval(timer);
    };
  }, []);

  const install = async () => {
    setInstalling(true);
    setResult(null);
    try {
      setResult({ ok: true, text: await invoke<string>("install_webcam") });
      setStatus(await invoke<WebcamStatus>("webcam_status"));
    } catch (err) {
      setResult({ ok: false, text: String(err) });
    } finally {
      setInstalling(false);
    }
  };

  return (
    <section className="card">
      <div className="label">
        PC web kamerası{" "}
        <span className="mono">
          {!status ? "…" : status.in_use ? "kullanımda" : status.installed ? "hazır" : "kurulu değil"}
        </span>
      </div>
      {status && !status.supported && (
        <p className="note warn">
          Telefonu web kamerası olarak göstermek Windows 11 gerektirir. Önizleme yine de çalışır.
        </p>
      )}
      {status?.supported && status.installed && (
        <p className="note ok">
          Uygulamalarda (Kamera, Teams, Zoom, Meet, OBS) kamera olarak{" "}
          <strong>PORTHOLE Camera</strong>'yı seçin.{" "}
          {status.in_use
            ? streaming
              ? "Telefon görüntüsü gönderiliyor."
              : "Bir uygulama kamerayı açtı; görüntü için telefonda kamerayı başlatın."
            : ""}
        </p>
      )}
      {status?.supported && !status.installed && (
        <>
          <p className="note warn">
            PORTHOLE Camera henüz kurulu değil; kurulunca tüm uygulamalar telefonu web kamerası
            olarak görür.
          </p>
          <div className="row">
            <button className="btn primary" onClick={install} disabled={installing}>
              {installing ? "Kuruluyor… (UAC penceresini onaylayın)" : "Sanal kamerayı kur"}
            </button>
          </div>
        </>
      )}
      {result && <p className={`note ${result.ok ? "ok" : "warn"}`}>{result.text}</p>}
    </section>
  );
}
