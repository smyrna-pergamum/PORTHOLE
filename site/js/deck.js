// The Control Deck acts on this page the way the app acts on the PC.
import { createCalculator } from "./calculator.js";
import { modal } from "./modal.js";
import { t, pct, locale } from "./i18n.js";

const TRACK_COUNT = 3;
const TRACK_SECONDS = 30;
const SWITCH_COMMIT_MS = 1300;
const MAX_DIM = 0.78;

export function initDeck() {
  const say = document.querySelector("[data-say-out]");
  const pads = new Map([...document.querySelectorAll(".pad[data-act]")].map((p) => [p.dataset.act, p]));
  if (!pads.size) return;

  const tell = (act) => { if (say) say.textContent = t(`say.${act}`); };
  const actions = {
    ...media(pads),
    ...volume(pads),
    shot: screenshot,
    lock: lockScreen(),
    calc: calculatorToggle(pads.get("calc")),
    start: startMenu(pads.get("start")),
    alttab: altTab(),
  };

  pads.forEach((pad, act) => {
    pad.addEventListener("click", () => {
      actions[act]?.(pad);
      tell(act);
    });
  });
  brightness();
  document.addEventListener("langchange", () => { if (say) say.textContent = t("deck.say"); });
}

function media(pads) {
  const title = document.querySelector("[data-np-title]");
  const state = document.querySelector("[data-np-state]");
  const bar = document.querySelector("[data-np-bar]");
  let track = 0;
  let progress = 0;
  let playing = false;
  let lastTick = 0;
  let frame = 0;

  const draw = () => {
    if (title) title.textContent = t("np.track", { n: track + 1 });
    if (state) state.textContent = t(playing ? "np.playing" : "np.stopped");
    bar?.style.setProperty("--p", progress.toFixed(4));
    pads.get("play")?.setAttribute("aria-pressed", String(playing));
  };
  const tick = (t) => {
    if (!playing) return;
    if (lastTick) progress += (t - lastTick) / 1000 / TRACK_SECONDS;
    lastTick = t;
    if (progress >= 1) { track = (track + 1) % TRACK_COUNT; progress = 0; }
    draw();
    frame = requestAnimationFrame(tick);
  };
  const setPlaying = (on) => {
    playing = on;
    lastTick = 0;
    cancelAnimationFrame(frame);
    if (on) frame = requestAnimationFrame(tick);
    draw();
  };
  // Stop when the deck scrolls away, so nothing loops off-screen.
  const deck = document.querySelector(".deck");
  if (deck && "IntersectionObserver" in window) {
    new IntersectionObserver(([e]) => { if (!e.isIntersecting && playing) setPlaying(false); }).observe(deck);
  }
  document.addEventListener("langchange", draw);
  return {
    play: () => setPlaying(!playing),
    next: () => { track = (track + 1) % TRACK_COUNT; progress = 0; draw(); },
  };
}

function volume(pads) {
  const range = document.getElementById("vol");
  const out = document.querySelector('output[for="vol"]');
  const show = () => { if (out && range) out.textContent = range.disabled ? t("vol.muted") : pct(range.value); };
  range?.addEventListener("input", show);
  document.addEventListener("langchange", show);
  return {
    mute: () => {
      const pad = pads.get("mute");
      const on = pad.getAttribute("aria-pressed") !== "true";
      pad.setAttribute("aria-pressed", String(on));
      if (range) range.disabled = on;
      show();
    },
  };
}

function brightness() {
  const range = document.querySelector("input[data-dim]");
  const out = range && document.querySelector(`output[for="${range.id}"]`);
  const root = document.documentElement;
  const show = () => { if (out) out.textContent = pct(range.value); };
  range?.addEventListener("input", () => {
    show();
    root.style.setProperty("--dim", (((100 - Number(range.value)) / 90) * MAX_DIM).toFixed(3));
  });
  if (range) document.addEventListener("langchange", show);
}

function screenshot() {
  const flash = document.querySelector(".flash");
  if (!flash) return;
  flash.classList.remove("go");
  void flash.offsetWidth;
  flash.classList.add("go");
}

function lockScreen() {
  const lock = document.querySelector(".lock");
  const clock = document.querySelector("[data-clock]");
  const date = document.querySelector("[data-date]");
  if (!lock) return () => {};
  let timer = 0;
  const paint = () => {
    const d = new Date();
    if (clock) clock.textContent = d.toLocaleTimeString(locale(), { hour: "2-digit", minute: "2-digit" });
    if (date) date.textContent = d.toLocaleDateString(locale(), { weekday: "long", day: "numeric", month: "long" });
  };
  const dialog = modal(lock, {
    onOpen: () => { paint(); timer = setInterval(paint, 10000); lock.querySelector("[data-unlock]")?.focus(); },
    onClose: () => clearInterval(timer),
    closeOnAnyKey: true,
  });
  lock.querySelector("[data-unlock]")?.addEventListener("click", dialog.close);
  lock.addEventListener("click", (e) => { if (e.target === lock) dialog.close(); });
  return (pad) => dialog.open(pad);
}

function calculatorToggle(pad) {
  const panel = document.querySelector(".calc");
  if (!panel || !pad) return () => {};
  createCalculator(panel);
  const close = () => { panel.hidden = true; pad.setAttribute("aria-pressed", "false"); pad.focus(); };
  panel.querySelector("[data-calc-close]")?.addEventListener("click", close);
  panel.addEventListener("keydown", (e) => { if (e.key === "Escape") close(); });
  return () => {
    const open = panel.hidden;
    panel.hidden = !open;
    pad.setAttribute("aria-pressed", String(open));
    if (open) panel.querySelector("[data-c='7']")?.focus();
  };
}

function startMenu(pad) {
  const menu = document.querySelector(".startmenu");
  if (!menu || !pad) return () => {};
  const close = () => { menu.hidden = true; pad.setAttribute("aria-expanded", "false"); };
  pad.setAttribute("aria-expanded", "false");
  menu.querySelectorAll("a").forEach((a) => a.addEventListener("click", close));
  menu.addEventListener("keydown", (e) => { if (e.key === "Escape") { close(); pad.focus(); } });
  document.addEventListener("pointerdown", (e) => {
    if (!menu.hidden && !menu.contains(e.target) && !pad.contains(e.target)) close();
  });
  return () => {
    const open = menu.hidden;
    menu.hidden = !open;
    pad.setAttribute("aria-expanded", String(open));
    if (open) menu.querySelector("a")?.focus();
  };
}

function altTab() {
  const box = document.querySelector(".switcher");
  const list = box?.querySelector("[data-switch]");
  if (!box || !list) return () => {};
  const sections = [...document.querySelectorAll("main section[aria-labelledby]")].map((s) => ({
    el: s,
    title: document.getElementById(s.getAttribute("aria-labelledby"))?.textContent ?? "",
  }));
  let sel = 0;
  let timer = 0;
  let opener = null;

  const go = (i) => {
    clearTimeout(timer);
    dialog.close();
    sections[i]?.el.scrollIntoView({ behavior: matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth" });
  };
  const draw = () => {
    list.replaceChildren(...sections.map((s, i) => {
      const li = document.createElement("li");
      const b = document.createElement("button");
      b.type = "button";
      b.textContent = s.title;
      b.setAttribute("aria-current", String(i === sel));
      b.addEventListener("click", () => go(i));
      li.append(b);
      return li;
    }));
    list.querySelectorAll("button")[sel]?.focus();
  };
  const dialog = modal(box, { onClose: () => clearTimeout(timer) });
  box.addEventListener("click", (e) => { if (e.target === box) dialog.close(); });

  return (pad) => {
    opener = pad;
    const current = sections.findIndex((s) => s.el.getBoundingClientRect().bottom > window.innerHeight / 2);
    sel = box.hidden ? (current + 1) % sections.length : (sel + 1) % sections.length;
    if (box.hidden) dialog.open(opener);
    draw();
    clearTimeout(timer);
    timer = setTimeout(() => go(sel), SWITCH_COMMIT_MS);
  };
}
