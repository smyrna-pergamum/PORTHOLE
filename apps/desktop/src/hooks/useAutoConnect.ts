// Auto-connect via USB on mount; retries every 5s while not connected.
import { useEffect } from "react";
import { useStore } from "../store/useStore";

export function useAutoConnect() {
  const connState = useStore((s) => s.connState);
  const connect = useStore((s) => s.connect);

  useEffect(() => {
    if (connState === "idle") connect("usb");
    // Only on mount: later reconnects are handled by the retry effect below.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    if (connState !== "failed") return;
    const id = setTimeout(() => connect("usb"), 5000);
    return () => clearTimeout(id);
  }, [connState, connect]);
}
