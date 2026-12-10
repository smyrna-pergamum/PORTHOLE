// Auto-connect via USB on mount; retries every 5s while not connected.
import { useEffect } from "react";
import { useStore } from "../store/useStore";

export function useAutoConnect() {
  const { connState, connect } = useStore();

  useEffect(() => {
    if (connState === "idle") connect("usb");
  }, []);

  useEffect(() => {
    if (connState !== "failed") return;
    const id = setTimeout(() => connect("usb"), 5000);
    return () => clearTimeout(id);
  }, [connState]);
}
