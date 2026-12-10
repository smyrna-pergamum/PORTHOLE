import { t } from "./i18n.js";

// A small calculator that evaluates left to right, like a pocket one. No eval.
const MAX_DIGITS = 12;
const OPS = {
  "+": (a, b) => a + b,
  "−": (a, b) => a - b,
  "×": (a, b) => a * b,
  "÷": (a, b) => (b === 0 ? NaN : a / b),
};

const format = (n) => (Number.isFinite(n) ? String(Number(n.toPrecision(10))).replace(".", ",") : t("calc.undefined"));

export function createCalculator(panel) {
  const out = panel.querySelector("[data-calc-out]");
  let state = { acc: null, op: null, cur: "0", fresh: false };

  const show = (text) => { if (out) out.textContent = text; };
  const value = () => Number(state.cur.replace(",", "."));

  const input = (c) => {
    if (/^\d$/.test(c)) {
      const cur = state.fresh || state.cur === "0" || !/^[\d,.-]+$/.test(state.cur) ? c : state.cur + c;
      state = { ...state, cur: cur.slice(0, MAX_DIGITS), fresh: false };
    } else if (c === "C") {
      state = { acc: null, op: null, cur: "0", fresh: false };
    } else if (c === "=") {
      if (state.op && state.acc !== null) {
        state = { acc: null, op: null, cur: format(OPS[state.op](state.acc, value())), fresh: true };
      }
    } else if (OPS[c]) {
      const acc = state.op && !state.fresh && state.acc !== null ? OPS[state.op](state.acc, value()) : state.acc ?? value();
      state = { acc, op: c, cur: format(acc), fresh: true };
    }
    show(state.cur);
  };

  panel.querySelectorAll("[data-c]").forEach((b) => b.addEventListener("click", () => input(b.dataset.c)));
  panel.addEventListener("keydown", (e) => {
    const map = { "+": "+", "-": "−", "*": "×", "/": "÷", Enter: "=", "=": "=", Escape: null, c: "C", Delete: "C" };
    const c = /^\d$/.test(e.key) ? e.key : map[e.key];
    if (!c) return;
    e.preventDefault();
    input(c);
  });
}
