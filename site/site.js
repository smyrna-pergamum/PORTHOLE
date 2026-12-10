// PORTHOLE site: the cursor trail and the small live demos.
(() => {
  document.documentElement.classList.add("js");
  const reduce = matchMedia("(prefers-reduced-motion: reduce)");

  // --- Cursor trail: PORTHOLE tiles spawn along the pointer path in the hero and download band.
  const layer = document.querySelector(".trail");
  const tpl = document.getElementById("trail-cards");
  const kinds = tpl ? [...tpl.content.children] : [];
  const live = [];
  const SPACING = 110;
  const LIFETIME = 900;
  const MAX_LIVE = 8;
  let next = 0;
  let last = null;

  const leave = (el) => {
    const at = live.indexOf(el);
    if (at < 0) return;
    live.splice(at, 1);
    el.classList.remove("in");
    el.classList.add("out");
    setTimeout(() => el.remove(), 500);
  };

  const spawn = (x, y) => {
    if (!layer || !kinds.length) return;
    const el = kinds[next++ % kinds.length].cloneNode(true);
    el.style.setProperty("--x", `${x}px`);
    el.style.setProperty("--y", `${y}px`);
    el.style.setProperty("--r", `${(Math.random() * 10 - 5).toFixed(1)}deg`);
    layer.append(el);
    live.push(el);
    requestAnimationFrame(() => requestAnimationFrame(() => el.classList.add("in")));
    setTimeout(() => leave(el), LIFETIME);
    if (live.length > MAX_LIVE) leave(live[0]);
  };

  document.querySelectorAll("[data-trail]").forEach((zone) => {
    zone.addEventListener("pointermove", (e) => {
      if (reduce.matches || e.pointerType !== "mouse") return;
      if (e.target.closest("a, button")) return;
      if (last && Math.hypot(e.clientX - last[0], e.clientY - last[1]) < SPACING) return;
      last = [e.clientX, e.clientY];
      spawn(e.clientX, e.clientY);
    });
    zone.addEventListener("pointerdown", (e) => {
      if (reduce.matches || e.pointerType === "mouse" || e.target.closest("a, button")) return;
      spawn(e.clientX, e.clientY);
    });
  });

  // --- Display modes: the diagram follows the chosen Win+P mode.
  const MODES = {
    pc_only: { pc: "1", phone: null, note: "Telefonun ekranı boş kalır; PC her zamanki gibi çalışır." },
    duplicate: { pc: "1", phone: "1", note: "Telefon, PC ekranının aynısını gösterir." },
    extend: { pc: "1", phone: "2", note: "Telefon ikinci masaüstü olur; pencereleri ona sürükleyebilirsin." },
    second_only: { pc: null, phone: "2", note: "PC ekranı kapanır, masaüstü yalnızca telefonda kalır." },
  };
  const figure = document.querySelector(".diagram");
  const note = document.querySelector("[data-note]");
  const paint = (screen, value) => {
    if (!screen) return;
    screen.textContent = value ?? "";
    screen.classList.toggle("off", value === null);
    screen.classList.toggle("two", value === "2");
  };
  document.querySelectorAll('.modes input[name="mode"]').forEach((input) => {
    input.addEventListener("change", () => {
      const mode = MODES[input.value];
      if (!mode || !figure) return;
      figure.dataset.mode = input.value;
      paint(figure.querySelector("[data-pc]"), mode.pc);
      paint(figure.querySelector("[data-phone]"), mode.phone);
      if (note) note.textContent = mode.note;
    });
  });

  // --- Control deck: each pad explains what it does on the PC.
  const say = document.querySelector("[data-say-out]");
  document.querySelectorAll(".pad").forEach((pad) => {
    pad.addEventListener("click", () => {
      if (pad.hasAttribute("aria-pressed")) {
        pad.setAttribute("aria-pressed", String(pad.getAttribute("aria-pressed") !== "true"));
      }
      if (say) say.textContent = pad.dataset.say ?? "";
    });
  });
  document.querySelectorAll("input[data-out]").forEach((range) => {
    const out = document.querySelector(`output[for="${range.id}"]`);
    range.addEventListener("input", () => {
      if (out) out.textContent = `%${range.value}`;
    });
  });

  // --- On-screen keyboard: sticky modifiers like the app.
  const typed = document.querySelector("[data-typed]");
  const MODS = new Set(["Shift", "Ctrl", "Alt", "Win"]);
  const SHIFTED = { "`": "~", 1: "!", 2: "@", 3: "#", 4: "$", 5: "%", 6: "^", 7: "&", 8: "*", 9: "(", 0: ")", "-": "_", "=": "+", "[": "{", "]": "}", "\\": "|", ";": ":", "'": '"', ",": "<", ".": ">", "/": "?" };
  const MAX_TYPED = 60;
  let held = new Set();
  let caps = false;

  const setText = (value) => {
    if (typed) typed.textContent = value.slice(-MAX_TYPED);
  };
  const flash = (key) => {
    key.classList.add("hit");
    setTimeout(() => key.classList.remove("hit"), 140);
  };
  const releaseMods = () => {
    held = new Set();
    document.querySelectorAll(".key[aria-pressed]").forEach((k) => k.setAttribute("aria-pressed", "false"));
  };

  const press = (label) => {
    const current = typed ? typed.textContent : "";
    if (MODS.has(label)) {
      held = new Set(held);
      held.has(label) ? held.delete(label) : held.add(label);
      return;
    }
    if (label === "Caps") { caps = !caps; return; }
    if (held.has("Ctrl") || held.has("Alt") || held.has("Win")) {
      setText(`${current}[${[...held, label].join("+")}]`);
      releaseMods();
      return;
    }
    const shift = held.has("Shift");
    let out = "";
    if (label === "Space") out = " ";
    else if (label === "Enter") out = " ↵ ";
    else if (label === "⌫") { setText(current.slice(0, -1)); releaseMods(); return; }
    else if (label.length === 1) {
      const upper = shift !== caps;
      out = /[a-z]/.test(label) ? (upper ? label.toUpperCase() : label) : (shift ? SHIFTED[label] ?? label : label);
    }
    if (out) setText(current + out);
    releaseMods();
  };

  document.querySelectorAll(".key").forEach((key) => {
    const label = key.dataset.k;
    if (MODS.has(label) || label === "Caps") key.setAttribute("aria-pressed", "false");
    key.addEventListener("click", () => {
      press(label);
      if (key.hasAttribute("aria-pressed")) {
        const on = label === "Caps" ? caps : held.has(label);
        key.setAttribute("aria-pressed", String(on));
      }
      flash(key);
    });
  });

  // Physical typing lights up the matching key while the keyboard section is in view.
  const board = document.querySelector(".keys");
  const visible = { now: false };
  if (board && "IntersectionObserver" in window) {
    new IntersectionObserver(([entry]) => { visible.now = entry.isIntersecting; }).observe(board);
  }
  document.addEventListener("keydown", (e) => {
    if (!visible.now || e.ctrlKey || e.metaKey || e.altKey) return;
    if (e.target.closest("input, textarea")) return;
    const name = { " ": "Space", Backspace: "⌫", Enter: "Enter", Tab: null }[e.key];
    if (name === null) return;
    const label = name ?? (e.key.length === 1 ? e.key.toLowerCase() : null);
    const key = label && [...document.querySelectorAll(".key")].find((k) => k.dataset.k === label || SHIFTED[k.dataset.k] === e.key);
    if (!key) return;
    if (e.key === " " || e.key === "Backspace") e.preventDefault();
    const shiftWas = held.has("Shift");
    if (e.shiftKey && !shiftWas) held = new Set([...held, "Shift"]);
    press(key.dataset.k);
    flash(key);
  });
})();
