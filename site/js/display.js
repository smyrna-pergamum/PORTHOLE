// Win+P modes with a window you can drag. The desktop is one coordinate space:
// x 0..1 is the PC, 1..2 the phone (when extended). Each screen draws its slice.
const W = 0.44;
const H = 0.48;

const MODES = {
  pc_only: { pc: 1, phone: 0, span: 1, note: "Telefonun ekranı boş kalır; PC her zamanki gibi çalışır." },
  duplicate: { pc: 1, phone: 1, span: 1, note: "Telefon, PC ekranının aynısını gösterir. Pencere ikisinde birden kıpırdar." },
  extend: { pc: 1, phone: 2, span: 2, note: "Telefon ikinci masaüstü olur. Pencereyi sağa, telefona sürükle." },
  second_only: { pc: 0, phone: 2, span: 1, note: "PC ekranı kapanır, masaüstü yalnızca telefonda kalır." },
};

export function initDisplay() {
  const figure = document.querySelector(".diagram");
  const note = document.querySelector("[data-note]");
  if (!figure) return;
  const pc = figure.querySelector("[data-pc]");
  const phone = figure.querySelector("[data-phone]");
  const pos = { x: 0.08, y: 0.18 };
  let mode = "duplicate";

  // Where the window sits on one screen, as a share of that screen; null = not there.
  const slice = (screenStart) => {
    const left = pos.x - screenStart;
    return left > -W && left < 1 ? left : null;
  };

  const place = (screen, role) => {
    const win = screen.querySelector("[data-win]");
    const num = screen.querySelector(".snum");
    screen.classList.toggle("off", role === 0);
    num.textContent = role === 0 ? "" : String(role);
    let left = null;
    if (role !== 0) {
      left = mode === "extend" ? slice(role - 1) : slice(0);
    }
    win.hidden = left === null;
    if (left !== null) {
      win.style.setProperty("--wx", `${(left / W) * 100}%`);
      win.style.setProperty("--wy", `${(pos.y / H) * 100}%`);
    }
  };

  const render = () => {
    const m = MODES[mode];
    figure.dataset.mode = mode;
    place(pc, m.pc);
    place(phone, m.phone);
  };

  const clamp = () => {
    const span = MODES[mode].span;
    pos.x = Math.min(Math.max(pos.x, 0), span - W);
    pos.y = Math.min(Math.max(pos.y, 0), 1 - H);
  };

  document.querySelectorAll('.modes input[name="mode"]').forEach((input) => {
    input.addEventListener("change", () => {
      if (!MODES[input.value]) return;
      mode = input.value;
      clamp();
      render();
      if (note) note.textContent = MODES[mode].note;
    });
  });

  figure.querySelectorAll("[data-win]").forEach((win) => {
    win.addEventListener("pointerdown", (e) => {
      const screen = win.parentElement;
      const box = screen.getBoundingClientRect();
      const start = { x: e.clientX, y: e.clientY, px: pos.x, py: pos.y };
      win.setPointerCapture(e.pointerId);
      const move = (ev) => {
        pos.x = start.px + (ev.clientX - start.x) / box.width;
        pos.y = start.py + (ev.clientY - start.y) / box.height;
        clamp();
        render();
      };
      const up = () => {
        win.removeEventListener("pointermove", move);
        win.removeEventListener("pointerup", up);
        win.removeEventListener("pointercancel", up);
      };
      win.addEventListener("pointermove", move);
      win.addEventListener("pointerup", up);
      win.addEventListener("pointercancel", up);
    });
  });

  render();
}
