// Pulls the devices Google lists for Gemini Nano (ML Kit GenAI, "Custom generation and agent device support") and
// writes them into web/public/index.html between the phones markers, plus web/public/phones.json.
// Run by hand now and then: node web/scripts/phones.mjs, then deploy Hosting. The list on the site is static between runs.
import { readFile, writeFile } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import path from "node:path";

const SOURCE = "https://developers.google.com/ml-kit/genai";
const here = path.dirname(fileURLToPath(import.meta.url));
const pub = path.join(here, "..", "public");

const res = await fetch(SOURCE, { headers: { "User-Agent": "ZeroBarsAI-site/1.0 (+https://zerobars-ai.web.app)" } });
if (!res.ok) throw new Error(`Google's page answered ${res.status}`);
const html = await res.text();

const entities = { "&amp;": "&", "&quot;": '"', "&#39;": "'", "&lt;": "<", "&gt;": ">", "&nbsp;": " " };
// The section runs from the "Custom generation and agent device support" heading to the next one. Headings can wrap
// across source lines, so they are matched with any whitespace.
const start = html.search(/Custom generation and\s+agent device support/);
const end = start < 0 ? -1 : start + 1 + html.slice(start + 1).search(/Text and image task\s+device support/);
if (start < 0 || end <= start) throw new Error("The device section moved on Google's page; nothing was changed.");
// Each brand is one <li> ("Samsung: Galaxy S25, Galaxy S25+, ..."), which may wrap over several source lines.
const brands = new Map();
const items = html.slice(start, end).split(/<li[^>]*>/i).slice(1)
  .map((li) => li.split(/<\/li>/i)[0].replace(/<[^>]+>/g, "").replace(/&[#\w]+;/g, (e) => entities[e] ?? " ").replace(/\s+/g, " ").trim());
for (const raw of items) {
  const m = raw.match(/^([A-Za-z][\w .&-]{1,20}):\s*(.+)$/);
  if (!m) continue;
  const brand = m[1].trim();
  const models = m[2].split(",").map((s) => s.trim().replace(/\s+/g, " ")).filter(Boolean)
    // "Galaxy S25" under Samsung reads fine; drop a repeated brand prefix like "vivo X200" -> "X200".
    .map((s) => (s.toLowerCase().startsWith(brand.toLowerCase() + " ") && !/^\d/.test(s.slice(brand.length + 1)) ? s.slice(brand.length + 1) : s));
  if (!models.length) continue;
  const set = brands.get(brand) ?? new Set();
  models.forEach((x) => set.add(x));
  brands.set(brand, set);
}
const total = [...brands.values()].reduce((n, s) => n + s.size, 0);
if (brands.size < 5 || total < 30) throw new Error(`Only ${total} devices parsed; the page format changed, nothing was changed.`);

const order = ["Google", "Samsung", "OnePlus", "Xiaomi"];
const list = [...brands.entries()]
  .map(([brand, set]) => ({ brand, models: [...set] }))
  .sort((a, b) => (order.indexOf(a.brand) + 1 || 99) - (order.indexOf(b.brand) + 1 || 99) || a.brand.localeCompare(b.brand));
const checked = new Date().toISOString().slice(0, 10);
const nice = new Date(checked + "T00:00:00Z").toLocaleDateString("en-GB", { day: "numeric", month: "long", year: "numeric", timeZone: "UTC" });

const esc = (s) => s.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
const rows = list.map((b) => `    <tr><th scope="row">${esc(b.brand)}</th><td>${esc(b.models.join(", "))}</td></tr>`).join("\n");
const block = `<!-- phones:start (written by web/scripts/phones.mjs) -->
<p><b>Answers with no signal need Gemini Nano on the phone.</b> These ${total} devices are on <a href="${SOURCE}#device-support">Google's list</a>, checked ${nice}. Google adds phones with updates: <a href="${SOURCE}#device-support">see the full, current list</a>.</p>
<div class="phones"><table>
${rows}
</table></div>
<!-- phones:end -->`;

const indexPath = path.join(pub, "index.html");
const index = await readFile(indexPath, "utf8");
const a = index.indexOf("<!-- phones:start");
const z = index.indexOf("<!-- phones:end -->");
if (a < 0 || z < 0) throw new Error("index.html has no phones markers.");
const old = index.slice(a, z + "<!-- phones:end -->".length);
const sameDevices = old.replace(/checked [^;]+;/, "") === block.replace(/checked [^;]+;/, "");
await writeFile(path.join(pub, "phones.json"), JSON.stringify({ source: SOURCE, checked, devices: total, brands: list }, null, 2) + "\n");
if (!sameDevices) await writeFile(indexPath, index.slice(0, a) + block + index.slice(z + "<!-- phones:end -->".length));
console.log(`${total} devices from ${brands.size} brands; ${sameDevices ? "no change" : "index.html updated"}`);
if (process.env.GITHUB_OUTPUT) await writeFile(process.env.GITHUB_OUTPUT, `changed=${!sameDevices}\n`, { flag: "a" });
