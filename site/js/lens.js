// The porthole: a round lens on the pointer that shows the hero as the phone
// sees it (a touchpad layer with hidden tiles). Fast moves spill tiles out of it.
const RADIUS = 150;
const EASE = 0.2;
const SPILL_SPEED = 22;

const PEEKS = [
  { kind: 2, x: "6%", y: "12%", r: -6 },
  { kind: 3, x: "38%", y: "8%", r: 4 },
  { kind: 6, x: "52%", y: "40%", r: -3 },
  { kind: 9, x: "28%", y: "26%", r: 7 },
  { kind: 1, x: "70%", y: "6%", r: 2 },
];

export function initLens(reduce, trail) {
  const hero = document.querySelector("[data-lens]");
  const reveal = hero?.querySelector(".hero-reveal");
  const ring = hero?.querySelector(".lens-ring");
  const tpl = document.getElementById("trail-cards");
  if (!hero || !reveal || !ring || !tpl) return;

  // The reveal layer is a copy of the hero, so the type lines up exactly.
  // It is rebuilt when the language changes.
  const build = () => {
    reveal.replaceChildren();
    hero.querySelectorAll(":scope > .hero-grid, :scope > .hint").forEach((node) => {
      const copy = node.cloneNode(true);
      copy.querySelectorAll("[id]").forEach((el) => el.removeAttribute("id"));
      copy.querySelectorAll("a, button").forEach((el) => el.setAttribute("tabindex", "-1"));
      reveal.append(copy);
    });
    const kinds = [...tpl.content.children];
    PEEKS.forEach(({ kind, x, y, r }) => {
      const tile = kinds[kind % kinds.length].cloneNode(true);
      tile.classList.add("peek");
      tile.style.setProperty("--px", x);
      tile.style.setProperty("--py", y);
      tile.style.setProperty("--r", `${r}deg`);
      reveal.append(tile);
    });
  };
  build();
  document.addEventListener("langchange", build);

  const target = { x: 0, y: 0, r: 0 };
  const now = { x: 0, y: 0, r: 0 };
  let frame = 0;

  const paint = () => {
    hero.style.setProperty("--lx", `${now.x}px`);
    hero.style.setProperty("--ly", `${now.y}px`);
    hero.style.setProperty("--lr", `${now.r}px`);
    hero.style.setProperty("--ls", (now.r / RADIUS).toFixed(3));
    hero.classList.toggle("lens-on", now.r > 1);
  };

  const step = () => {
    const dx = (target.x - now.x) * EASE;
    const dy = (target.y - now.y) * EASE;
    now.x += dx;
    now.y += dy;
    now.r += (target.r - now.r) * EASE;
    paint();
    const speed = Math.hypot(dx, dy);
    if (speed > SPILL_SPEED / 4 && Math.hypot(target.x - now.x, target.y - now.y) > SPILL_SPEED) {
      const box = hero.getBoundingClientRect();
      trail.along(box.left + now.x, box.top + now.y, dx * 0.8);
    }
    const settled = Math.abs(target.x - now.x) < 0.3 && Math.abs(target.y - now.y) < 0.3 && Math.abs(target.r - now.r) < 0.3;
    frame = settled ? 0 : requestAnimationFrame(step);
  };

  const aim = (e, r) => {
    const box = hero.getBoundingClientRect();
    target.x = e.clientX - box.left;
    target.y = e.clientY - box.top;
    target.r = r;
    if (now.r < 1) {
      now.x = target.x;
      now.y = target.y;
    }
    if (reduce.matches) {
      Object.assign(now, target);
      paint();
      return;
    }
    if (!frame) frame = requestAnimationFrame(step);
  };

  hero.addEventListener("pointermove", (e) => {
    if (e.pointerType === "mouse") aim(e, RADIUS);
  });
  hero.addEventListener("pointerleave", (e) => {
    if (e.pointerType === "mouse") aim(e, 0);
  });
  hero.addEventListener("pointerdown", (e) => {
    if (e.pointerType !== "mouse") aim(e, RADIUS * 0.75);
  });
}
