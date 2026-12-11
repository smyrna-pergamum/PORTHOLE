import { useEffect, useState } from "react";
import { invoke } from "@tauri-apps/api/core";
import Logo from "./Logo";
import type { Status } from "./types";
import ConnectionPanel from "./panels/ConnectionPanel";
import DisplayPanel from "./panels/DisplayPanel";
import CameraPanel from "./panels/CameraPanel";
import MicPanel from "./panels/MicPanel";

type Tab = "connection" | "display" | "camera" | "mic";

const TABS: { id: Tab; label: string }[] = [
  { id: "connection", label: "Bağlantı" },
  { id: "display", label: "Ekran" },
  { id: "camera", label: "Kamera" },
  { id: "mic", label: "Mikrofon" },
];

export default function App() {
  const [status, setStatus] = useState<Status | null>(null);
  const [tab, setTab] = useState<Tab>("connection");

  useEffect(() => {
    const load = () =>
      invoke<Status>("agent_status")
        .then(setStatus)
        .catch((err) => console.warn("agent_status failed:", err));
    load();
    const id = setInterval(load, 1000);
    return () => clearInterval(id);
  }, []);

  const resetPairing = async (redo: () => Promise<void>) => {
    if (!window.confirm("Eşleşmiş tüm telefonların bağlantısı geçersiz olacak. Devam edilsin mi?")) return;
    await invoke("reset_pairing");
    await redo();
  };

  const clients = status?.clients ?? [];
  const connected = clients.length > 0;

  return (
    <main className="app">
      <header className="header">
        <Logo live={connected} />
        <div className="grow">
          <h1>PORTHOLE Agent</h1>
          <p className="muted">{status ? `${status.host} · v${status.version}` : "Başlatılıyor…"}</p>
        </div>
        <span className={`pill ${connected ? "pill-ok" : ""}`}>
          <span className={`dot ${connected ? "dot-live" : ""}`} />
          {connected ? "Bağlı" : "Bekliyor"}
        </span>
      </header>

      <nav className="segmented tabs">
        {TABS.map((t) => (
          <button key={t.id} className={tab === t.id ? "active" : ""} onClick={() => setTab(t.id)}>
            {t.label}
          </button>
        ))}
      </nav>

      {tab === "connection" && <ConnectionPanel clients={clients} onReset={resetPairing} />}
      {tab === "display" && <DisplayPanel />}
      {tab === "camera" && <CameraPanel clients={clients} />}
      {tab === "mic" && <MicPanel clients={clients} />}

      <footer className="footer">
        <span className="mono muted">
          {status?.ip ?? "—"}:{status?.port ?? 7437}
        </span>
        <span className="hint">Küçültünce sistem tepsisinde çalışır.</span>
      </footer>
    </main>
  );
}
