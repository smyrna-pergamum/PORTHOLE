// Tiles of the app that appear at a point and fade, like the reference trail.
const SPACING = 110;
const LIFETIME = 900;
const MAX_LIVE = 8;

export function createTrail(reduce) {
  const layer = document.querySelector(".trail");
  const tpl = document.getElementById("trail-cards");
  const kinds = tpl ? [...tpl.content.children] : [];
  const live = [];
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

  // `tilt` leans the tile in the direction of travel.
  const spawn = (x, y, tilt = Math.random() * 10 - 5) => {
    if (!layer || !kinds.length || reduce.matches) return;
    const el = kinds[next++ % kinds.length].cloneNode(true);
    el.style.setProperty("--x", `${x}px`);
    el.style.setProperty("--y", `${y}px`);
    el.style.setProperty("--r", `${Math.max(-14, Math.min(14, tilt)).toFixed(1)}deg`);
    layer.append(el);
    live.push(el);
    requestAnimationFrame(() => requestAnimationFrame(() => el.classList.add("in")));
    setTimeout(() => leave(el), LIFETIME);
    if (live.length > MAX_LIVE) leave(live[0]);
  };

  // Spawns only after the pointer has travelled far enough.
  const along = (x, y, tilt) => {
    if (last && Math.hypot(x - last[0], y - last[1]) < SPACING) return;
    last = [x, y];
    spawn(x, y, tilt);
  };

  document.querySelectorAll("[data-trail]").forEach((zone) => {
    zone.addEventListener("pointermove", (e) => {
      if (e.pointerType !== "mouse" || e.target.closest("a, button")) return;
      along(e.clientX, e.clientY, e.movementX * 0.6);
    });
    zone.addEventListener("pointerdown", (e) => {
      if (e.pointerType === "mouse" || e.target.closest("a, button")) return;
      spawn(e.clientX, e.clientY);
    });
  });

  return { spawn, along };
}
