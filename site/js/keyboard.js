// On-screen keyboard with sticky modifiers, like the app's.
const MODS = new Set(["Shift", "Ctrl", "Alt", "Win"]);
const SHIFTED = { "`": "~", 1: "!", 2: "@", 3: "#", 4: "$", 5: "%", 6: "^", 7: "&", 8: "*", 9: "(", 0: ")", "-": "_", "=": "+", "[": "{", "]": "}", "\\": "|", ";": ":", "'": '"', ",": "<", ".": ">", "/": "?" };
const MAX_TYPED = 60;

export function initKeyboard() {
  const typed = document.querySelector("[data-typed]");
  const keys = [...document.querySelectorAll(".key")];
  if (!typed || !keys.length) return;
  let held = new Set();
  let caps = false;

  const setText = (value) => { typed.textContent = value.slice(-MAX_TYPED); };
  const flash = (key) => {
    key.classList.add("hit");
    setTimeout(() => key.classList.remove("hit"), 140);
  };
  const syncPressed = () => keys.forEach((k) => {
    if (!k.hasAttribute("aria-pressed")) return;
    const on = k.dataset.k === "Caps" ? caps : held.has(k.dataset.k);
    k.setAttribute("aria-pressed", String(on));
  });

  const charFor = (label) => {
    if (label === "Space") return " ";
    if (label === "Enter") return " ↵ ";
    if (label.length !== 1) return "";
    const shift = held.has("Shift");
    if (/[a-z]/.test(label)) return shift !== caps ? label.toUpperCase() : label;
    return shift ? SHIFTED[label] ?? label : label;
  };

  const press = (label) => {
    const current = typed.textContent;
    if (MODS.has(label)) {
      held = new Set(held);
      held.has(label) ? held.delete(label) : held.add(label);
    } else if (label === "Caps") {
      caps = !caps;
    } else if (held.has("Ctrl") || held.has("Alt") || held.has("Win")) {
      setText(`${current}[${[...held, label].join("+")}]`);
      held = new Set();
    } else if (label === "⌫") {
      setText(current.slice(0, -1));
      held = new Set();
    } else {
      setText(current + charFor(label));
      held = new Set();
    }
    syncPressed();
  };

  keys.forEach((key) => {
    const label = key.dataset.k;
    if (MODS.has(label) || label === "Caps") key.setAttribute("aria-pressed", "false");
    key.addEventListener("click", () => {
      press(label);
      flash(key);
    });
  });

  // Physical typing lights up the matching key while the keyboard is in view.
  let visible = false;
  const board = document.querySelector(".keys");
  if (board && "IntersectionObserver" in window) {
    new IntersectionObserver(([entry]) => { visible = entry.isIntersecting; }).observe(board);
  }
  document.addEventListener("keydown", (e) => {
    if (!visible || e.ctrlKey || e.metaKey || e.altKey) return;
    if (e.target.closest("input, textarea, [role='dialog']")) return;
    const named = { " ": "Space", Backspace: "⌫", Enter: "Enter" }[e.key];
    const label = named ?? (e.key.length === 1 ? e.key.toLowerCase() : null);
    const key = label && keys.find((k) => k.dataset.k === label || SHIFTED[k.dataset.k] === e.key);
    if (!key) return;
    if (e.key === " " || e.key === "Backspace") e.preventDefault();
    if (e.shiftKey) held = new Set([...held, "Shift"]);
    press(key.dataset.k);
    flash(key);
  });
}
