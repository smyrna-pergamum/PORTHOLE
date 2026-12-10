// Minimal dialog handling: show, keep focus inside, close on Escape, restore focus.
export function modal(el, { onOpen, onClose, closeOnAnyKey = false } = {}) {
  let opener = null;
  const focusables = () => [...el.querySelectorAll("button, a[href]")];

  const keydown = (e) => {
    if (e.key === "Escape" || (closeOnAnyKey && e.key !== "Tab" && e.key !== "Shift")) {
      e.preventDefault();
      close();
      return;
    }
    if (e.key !== "Tab") return;
    const items = focusables();
    if (!items.length) return;
    const first = items[0];
    const last = items[items.length - 1];
    if (e.shiftKey && document.activeElement === first) { e.preventDefault(); last.focus(); }
    else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); first.focus(); }
  };

  function open(from) {
    if (!el.hidden) return;
    opener = from ?? document.activeElement;
    el.hidden = false;
    document.addEventListener("keydown", keydown, true);
    onOpen?.();
  }

  function close() {
    if (el.hidden) return;
    el.hidden = true;
    document.removeEventListener("keydown", keydown, true);
    onClose?.();
    opener?.focus?.({ preventScroll: true });
  }

  return { open, close };
}
