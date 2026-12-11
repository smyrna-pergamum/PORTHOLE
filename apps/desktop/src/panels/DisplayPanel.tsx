import { useEffect, useState } from "react";
import { invoke } from "@tauri-apps/api/core";
import type { DisplaySupport } from "../types";

export default function DisplayPanel() {
  const [support, setSupport] = useState<DisplaySupport | null>(null);
  const [installing, setInstalling] = useState(false);
  const [result, setResult] = useState<{ ok: boolean; text: string } | null>(null);

  const install = async () => {
    setInstalling(true);
    setResult(null);
    try {
      setResult({ ok: true, text: await invoke<string>("install_virtual_display") });
      setSupport(await invoke<DisplaySupport>("display_support"));
    } catch (err) {
      setResult({ ok: false, text: String(err) });
    } finally {
      setInstalling(false);
    }
  };

  useEffect(() => {
    const load = () =>
      invoke<DisplaySupport>("display_support")
        .then(setSupport)
        .catch((err) => console.warn("display_support failed:", err));
    load();
    const timer = window.setInterval(load, 3000);
    return () => window.clearInterval(timer);
  }, []);

  const drivers = support?.virtual_displays ?? [];
  const canExtend = (support?.monitors ?? 0) >= 2 || drivers.length > 0;

  return (
    <section className="card">
      <div className="label">
        Ekran desteği <span className="mono">{support ? `${support.monitors} ekran` : "…"}</span>
      </div>
      <div className="modes">
        <div className="mode ok">
          <b>Çoğalt</b>
          <span>Her zaman çalışır: telefon PC ekranını gösterir.</span>
        </div>
        <div className={`mode ${canExtend ? "ok" : "off"}`}>
          <b>Genişlet · Yalnızca ikinci ekran</b>
          <span>
            {canExtend
              ? "Kullanılabilir: telefon masaüstünün devamı olur."
              : "Sanal ekran sürücüsü gerekir; şu an seçilirse Çoğalt olarak çalışır."}
          </span>
        </div>
      </div>

      {drivers.map((d) => (
        <p className="note ok" key={d.name}>
          Sanal ekran: {d.name} · {d.active ? "etkin" : "hazır (Genişlet seçilince açılır)"}
        </p>
      ))}

      {drivers.length === 0 && (
        <>
          <p className="note warn">
            Windows bu PC'de tek ekran görüyor. Telefonun gerçek ikinci ekran olması için PORTHOLE ile
            gelen Virtual Display Driver (IddCx, MIT) kurulmalı. Kurulum bir kez yönetici izni ister;
            sanal ekran yalnızca telefon Genişlet ile bağlıyken açılır.
          </p>
          <button className="btn primary" onClick={install} disabled={installing}>
            {installing ? "Kuruluyor… (UAC penceresini onaylayın)" : "Sanal ekranı kur"}
          </button>
          <button className="link" onClick={() => invoke("open_driver_page")}>
            Sürücünün proje sayfası
          </button>
        </>
      )}
      {result && <p className={`note ${result.ok ? "ok" : "warn"}`}>{result.text}</p>}
    </section>
  );
}
