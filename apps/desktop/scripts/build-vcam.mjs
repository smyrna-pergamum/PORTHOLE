// Builds PORTHOLE Camera (crates/vcam, a Windows DLL the camera service loads)
// and puts it where the Tauri bundle picks it up: src-tauri/drivers/vcam.
import { execFileSync } from "node:child_process";
import { copyFileSync, mkdirSync, statSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

if (process.platform !== "win32") {
  console.log("build-vcam: not Windows, skipped");
  process.exit(0);
}

const here = dirname(fileURLToPath(import.meta.url));
const root = resolve(here, "../../..");
execFileSync("cargo", ["build", "--release", "-p", "porthole-vcam", "--features", "dll"], {
  cwd: root,
  stdio: "inherit",
});

const built = join(root, "target", "release", "porthole_vcam.dll");
const target = join(here, "..", "src-tauri", "drivers", "vcam", "porthole_vcam.dll");
mkdirSync(dirname(target), { recursive: true });
copyFileSync(built, target);
console.log(`build-vcam: ${statSync(target).size} bytes -> ${target}`);
