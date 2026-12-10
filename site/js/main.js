// PORTHOLE site: wires the interactive pieces. Every piece is optional;
// the page reads fine with scripting off.
import { createTrail } from "./trail.js";
import { initLens } from "./lens.js";
import { initDisplay } from "./display.js";
import { initDeck } from "./deck.js";
import { initKeyboard } from "./keyboard.js";

document.documentElement.classList.add("js");
const reduce = matchMedia("(prefers-reduced-motion: reduce)");
const trail = createTrail(reduce);

initLens(reduce, trail);
initDisplay();
initDeck();
initKeyboard();
