// Three languages. English lives in the HTML (so the page reads without
// scripting); Turkish and German come from the dictionaries below.
import { tr } from "./lang-tr.js";
import { de } from "./lang-de.js";

const SUPPORTED = ["en", "tr", "de"];
const STORAGE_KEY = "porthole-lang";
const LOCALES = { en: "en-GB", tr: "tr-TR", de: "de-DE" };

// Strings only the scripts use; the HTML carries the rest of the English.
const EN_SCRIPT = {
  "note.pc_only": "The phone screen stays empty; the PC works as usual.",
  "note.duplicate": "The phone shows exactly what the PC screen shows. The window moves on both.",
  "note.extend": "The phone becomes a second desktop. Drag the window right, onto the phone.",
  "note.second_only": "The PC screen turns off and the desktop lives on the phone.",
  "say.play": "Pauses or resumes whatever is playing.",
  "say.next": "Skips to the next track.",
  "say.mute": "Mutes the master volume; press again to unmute.",
  "say.shot": "Win+PrtScn: saves a screenshot to Pictures.",
  "say.lock": "Locks the PC; your password opens it again.",
  "say.calc": "Opens the Calculator, or closes it if it is open.",
  "say.start": "Opens or closes the Start menu.",
  "say.alttab": "Alt+Tab: switches between open windows.",
  "np.track": "Sample track {n}",
  "np.playing": "Playing",
  "np.stopped": "Stopped",
  "vol.muted": "Muted",
  "calc.undefined": "Undefined",
};

const DICTS = { en: EN_SCRIPT, tr, de };
let lang = "en";
const english = new Map();

const pick = () => {
  const fromUrl = new URLSearchParams(location.search).get("lang");
  if (SUPPORTED.includes(fromUrl)) return fromUrl;
  try {
    const saved = localStorage.getItem(STORAGE_KEY);
    if (SUPPORTED.includes(saved)) return saved;
  } catch {
    // Storage can be blocked; English is the default.
  }
  return "en";
};

/** Translates a key; `{name}` placeholders are filled from `vars`. */
export function t(key, vars = {}) {
  const text = DICTS[lang]?.[key] ?? english.get(key) ?? EN_SCRIPT[key] ?? key;
  return text.replace(/\{(\w+)\}/g, (_, k) => String(vars[k] ?? ""));
}

export const currentLang = () => lang;
export const locale = () => LOCALES[lang];

/** A percentage the way each language writes it: 56%, %56, 56 %. */
export function pct(value) {
  if (lang === "tr") return `%${value}`;
  if (lang === "de") return `${value} %`;
  return `${value}%`;
}

// Records the English text of every keyed node once, so switching back works.
function remember(root) {
  root.querySelectorAll("[data-i18n]").forEach((el) => {
    if (!english.has(el.dataset.i18n)) english.set(el.dataset.i18n, el.textContent);
  });
  root.querySelectorAll("[data-i18n-html]").forEach((el) => {
    if (!english.has(el.dataset.i18nHtml)) english.set(el.dataset.i18nHtml, el.innerHTML);
  });
  root.querySelectorAll("[data-i18n-attr]").forEach((el) => {
    el.dataset.i18nAttr.split(";").forEach((pair) => {
      const [attr, key] = pair.split(":");
      if (!english.has(key)) english.set(key, el.getAttribute(attr) ?? "");
    });
  });
}

/** Applies the current language to a document or a template's content. */
export function translate(root = document) {
  root.querySelectorAll("[data-i18n]").forEach((el) => { el.textContent = t(el.dataset.i18n); });
  // Only our own dictionaries feed innerHTML, never page input.
  root.querySelectorAll("[data-i18n-html]").forEach((el) => { el.innerHTML = t(el.dataset.i18nHtml); });
  root.querySelectorAll("[data-i18n-attr]").forEach((el) => {
    el.dataset.i18nAttr.split(";").forEach((pair) => {
      const [attr, key] = pair.split(":");
      el.setAttribute(attr, t(key));
    });
  });
  root.querySelectorAll("[data-pct]").forEach((el) => { el.textContent = pct(el.dataset.pct); });
}

function apply() {
  document.documentElement.lang = lang;
  translate(document);
  const tpl = document.getElementById("trail-cards");
  if (tpl) translate(tpl.content);
  const select = document.querySelector("[data-lang]");
  if (select) select.value = lang;
  document.dispatchEvent(new CustomEvent("langchange", { detail: { lang } }));
}

export function initI18n() {
  remember(document);
  const tpl = document.getElementById("trail-cards");
  if (tpl) remember(tpl.content);
  lang = pick();
  if (lang !== "en") apply();
  else document.querySelector("[data-lang]")?.setAttribute("value", "en");

  document.querySelector("[data-lang]")?.addEventListener("change", (e) => {
    const next = e.target.value;
    if (!SUPPORTED.includes(next)) return;
    lang = next;
    try { localStorage.setItem(STORAGE_KEY, lang); } catch { /* not persisted */ }
    const url = new URL(location.href);
    url.searchParams.set("lang", lang);
    history.replaceState(null, "", url);
    apply();
  });
}
