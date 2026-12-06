'use strict';
// Procedural asset generator for "The Forgotten Great One" mod.
// Generates: entity textures (+ glow maps), armor layers, item icons, and ModelSpecs.java
// Run: node tools/gen_assets.js
const fs = require('fs'), zlib = require('zlib'), path = require('path');
const ROOT = path.join(__dirname, '..');
const ASSETS = path.join(ROOT, 'src/main/resources/assets/greatsheep');
const JAVA = path.join(ROOT, 'src/main/java/com/greatsheep/client/model/ModelSpecs.java');

/* ---------------- PNG ---------------- */
const crcTable = (() => { const t = []; for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; t[n] = c >>> 0; } return t; })();
function crc32(buf) { let c = 0xffffffff; for (const b of buf) c = crcTable[(c ^ b) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; }
function chunk(type, data) { const len = Buffer.alloc(4); len.writeUInt32BE(data.length); const td = Buffer.concat([Buffer.from(type), data]); const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(td)); return Buffer.concat([len, td, crc]); }
class Img {
  constructor(w, h, fill = [0, 0, 0, 0]) { this.w = w; this.h = h; this.d = Buffer.alloc(w * h * 4); for (let i = 0; i < w * h; i++) { this.d[i * 4] = fill[0]; this.d[i * 4 + 1] = fill[1]; this.d[i * 4 + 2] = fill[2]; this.d[i * 4 + 3] = fill[3]; } }
  set(x, y, c) { x = Math.floor(x); y = Math.floor(y); if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4; this.d[i] = c[0]; this.d[i + 1] = c[1]; this.d[i + 2] = c[2]; this.d[i + 3] = c[3] === undefined ? 255 : c[3]; }
  get(x, y) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return [0, 0, 0, 0]; const i = (y * this.w + x) * 4; return [this.d[i], this.d[i + 1], this.d[i + 2], this.d[i + 3]]; }
  save(file) {
    fs.mkdirSync(path.dirname(file), { recursive: true });
    const raw = Buffer.alloc((this.w * 4 + 1) * this.h);
    for (let y = 0; y < this.h; y++) { raw[y * (this.w * 4 + 1)] = 0; this.d.copy(raw, y * (this.w * 4 + 1) + 1, y * this.w * 4, (y + 1) * this.w * 4); }
    const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(this.w, 0); ihdr.writeUInt32BE(this.h, 4); ihdr[8] = 8; ihdr[9] = 6; ihdr[10] = 0; ihdr[11] = 0; ihdr[12] = 0;
    fs.writeFileSync(file, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
  }
}
const hex = (s, a = 255) => [parseInt(s.slice(1, 3), 16), parseInt(s.slice(3, 5), 16), parseInt(s.slice(5, 7), 16), a];
const shade = (c, f) => [Math.min(255, Math.round(c[0] * f)), Math.min(255, Math.round(c[1] * f)), Math.min(255, Math.round(c[2] * f)), c[3]];
function hsh(x, y, s) { let h = (Math.imul(x | 0, 374761393) + Math.imul(y | 0, 668265263) + Math.imul(s | 0, 1274126177)) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); h ^= h >>> 16; return (h >>> 0) / 4294967296; }
function rng(seed) { let a = seed >>> 0; return () => { a |= 0; a = (a + 0x6D2B79F5) | 0; let t = Math.imul(a ^ (a >>> 15), 1 | a); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; }; }

/* ---------------- Palettes & styles ---------------- */
const PAL = {
  wool: ['#2c2834', '#342f3f', '#27222f', '#3c3647', '#302b3a'].map(h => hex(h)),
  woolDark: ['#17131f', '#1e1928', '#120f19', '#241d30', '#1b1624'].map(h => hex(h)),
  stone: ['#17121f', '#1f182b', '#271e36', '#130f1a'].map(h => hex(h)),
  bone: ['#3a3144', '#463c52', '#2e2638'].map(h => hex(h)),
  snout: ['#4b4256', '#554b61', '#40384a'].map(h => hex(h)),
  gold: ['#8a6a1f', '#b8923a', '#d9b650', '#f2d675'].map(h => hex(h)),
  ghost: ['#c9a8ff', '#b793f5', '#d8c0ff', '#a982ec'].map(h => hex(h)),
};
const PURPLE = hex('#a14bff'), PURPLE_L = hex('#d9a6ff'), WHITEP = hex('#ffd6ff');
const faceMul = c => c.face === 'top' ? 1.18 : c.face === 'bottom' ? 0.62 : (c.face === 'left' || c.face === 'right') ? 0.84 : 1;
const pick = (p, n) => p[Math.min(p.length - 1, Math.floor(n * p.length))];
const S = {};
S.wool = c => { let col = shade(pick(PAL.wool, hsh(c.ax >> 1, c.ay >> 1, c.seed)), faceMul(c)); let g = null; if (hsh(c.ax, c.ay, c.seed + 9) > 0.988) { col = hex('#6a2fc0'); g = hex('#8f45ff'); } return { c: col, g }; };
S.woolDark = c => { let col = shade(pick(PAL.woolDark, hsh(c.ax >> 1, c.ay >> 1, c.seed)), faceMul(c)); let g = null; if (hsh(c.ax, c.ay, c.seed + 5) > 0.975) { col = hex('#5a24a8'); g = hex('#8f45ff'); } return { c: col, g }; };
S.stone = c => {
  let col = shade(pick(PAL.stone, hsh(c.ax, c.ay, c.seed)), faceMul(c)); let g = null;
  const d = (c.ax + c.ay * 2 + c.seed * 3) % 13;
  if ((d === 0 || (d === 1 && hsh(c.ax, c.ay, c.seed + 4) > 0.6)) && hsh(c.ax, c.ay, c.seed + 3) > 0.3) { col = PURPLE; g = PURPLE; }
  if (c.lx === 0 || c.ly === 0 || c.lx === c.w - 1 || c.ly === c.h - 1) col = shade(col, 0.7);
  return { c: col, g };
};
S.horn = c => {
  let col = shade(pick(PAL.bone, hsh(c.ax, c.ay, c.seed)), faceMul(c)); let g = null;
  const r = (c.face === 'top' || c.face === 'bottom') ? c.ly : c.ly % 6;
  if (r === 0) { col = hex('#a07c2a'); } else if (r === 1) col = shade(col, 0.7);
  if (hsh(c.ax, c.ay, c.seed + 2) > 0.96) { col = PURPLE; g = PURPLE; }
  return { c: col, g };
};
S.horntip = c => ({ c: shade(PURPLE_L, 0.9 + hsh(c.ax, c.ay, c.seed) * 0.2), g: PURPLE_L });
S.hoof = c => {
  let col = shade(pick(PAL.stone, hsh(c.ax, c.ay, c.seed)), faceMul(c) * 1.1); let g = null;
  if (c.ly === 0 && c.face !== 'top' && c.face !== 'bottom') { col = PURPLE; g = PURPLE; }
  return { c: col, g };
};
S.gold = c => {
  const n = hsh(c.ax, c.ay, c.seed); let col = shade(pick(PAL.gold, n * 0.8 + (c.ly === 0 ? 0.2 : 0)), faceMul(c));
  if (c.lx === 0 || c.lx === c.w - 1 || c.ly === c.h - 1) col = shade(col, 0.72);
  return { c: col, g: null };
};
S.snout = c => {
  let col = shade(pick(PAL.snout, hsh(c.ax >> 1, c.ay >> 1, c.seed)), faceMul(c)); let g = null;
  if (c.face === 'front') {
    const nx1 = Math.floor(c.w * 0.25), nx2 = c.w - 1 - nx1, ny = Math.floor(c.h * 0.4);
    if ((c.lx === nx1 || c.lx === nx2) && (c.ly === ny || c.ly === ny + 1)) { col = hex('#0c0912'); }
    if (c.ly === c.h - 2 && c.lx > 0 && c.lx < c.w - 1) col = hex('#1a1322');
  }
  return { c: col, g };
};
S.face = c => {
  if (c.face === 'front') {
    const ew = Math.max(2, Math.round(c.w * 0.22)), eh = Math.max(2, Math.round(c.h * 0.16)), ey = Math.round(c.h * 0.34);
    const ex1 = Math.max(1, Math.round(c.w * 0.12)), ex2 = c.w - ex1 - ew;
    for (const [ex, left] of [[ex1, true], [ex2, false]]) {
      const lx = c.lx - ex, ly = c.ly - ey;
      if (lx >= 0 && lx < ew && ly >= 0 && ly < eh) {
        const inner = left ? lx >= ew / 2 : lx < ew / 2; // inner side cut -> angry slant
        if (ly === 0 && inner) return { c: hex('#0c0912'), g: null };
        const core = ly === eh - 1 || (lx > 0 && lx < ew - 1 && ly >= 1);
        return { c: core ? WHITEP : PURPLE_L, g: core ? WHITEP : PURPLE };
      }
      if (ly === -1 && lx >= -1 && lx <= ew) return { c: hex('#0a070f'), g: null }; // brow
      if (ly === -2 && (left ? lx >= ew / 2 - 1 : lx <= ew / 2) && lx >= 0 && lx < ew) return { c: hex('#0a070f'), g: null };
    }
  }
  return S.woolDark(c);
};
S.rune = c => {
  if (c.face !== 'front') return S.stone(c);
  let col = shade(pick(PAL.stone, hsh(c.ax, c.ay, c.seed)), 1.2); let g = null;
  const cx = (c.w - 1) / 2, cy = (c.h - 1) / 2, r = Math.min(c.w, c.h) / 2 - 0.5;
  const dd = Math.abs(c.lx - cx) + Math.abs(c.ly - cy) * (c.w / c.h);
  if (Math.abs(dd - r) < 0.75 || dd < 1.2) { col = PURPLE_L; g = PURPLE_L; }
  else if (c.lx === 0 || c.ly === 0 || c.lx === c.w - 1 || c.ly === c.h - 1) { col = hex('#b8923a'); }
  return { c: col, g };
};
S.glow = c => ({ c: shade(PURPLE_L, 0.85 + hsh(c.ax, c.ay, c.seed) * 0.3), g: PURPLE_L });
S.chain = c => ({ c: ((c.lx + c.ly) % 2 === 0) ? hex('#b8923a') : hex('#6b5218'), g: null });
S.ghost = c => {
  const n = hsh(c.ax >> 1, c.ay >> 1, c.seed); const col = shade(pick(PAL.ghost, n), faceMul(c)); col[3] = 150 + Math.floor(n * 60);
  return { c: col, g: null };
};
S.ghostface = c => {
  if (c.face === 'front') {
    const ew = Math.max(1, Math.round(c.w * 0.25)), ey = Math.round(c.h * 0.4);
    const ex1 = 1, ex2 = c.w - 1 - ew;
    for (const ex of [ex1, ex2]) if (c.lx >= ex && c.lx < ex + ew && c.ly >= ey && c.ly < ey + 2) return { c: hex('#2a0a4a'), g: WHITEP };
  }
  return S.ghost(c);
};
// armor styles
S.armor = c => {
  let col = shade(pick(PAL.stone, hsh(c.ax, c.ay, c.seed)), faceMul(c) * 1.15); let g = null;
  const o = c.opt || {};
  if (o.gold && c.ly >= o.gold[0] && c.ly <= o.gold[1] && c.face !== 'top' && c.face !== 'bottom') return { c: shade(pick(PAL.gold, 0.4 + hsh(c.ax, c.ay, 3) * 0.5), faceMul(c)), g: null };
  if (o.goldTop && c.face === 'top') return { c: shade(pick(PAL.gold, 0.5 + hsh(c.ax, c.ay, 3) * 0.4), 1), g: null };
  const edge = c.lx === 0 || c.ly === 0 || c.lx === c.w - 1 || c.ly === c.h - 1;
  if (edge && (c.face === 'front' || c.face === 'back')) col = hex('#7a3fd1');
  else if (edge) col = shade(col, 0.7);
  const d = (c.ax + c.ay * 3 + c.seed) % 11;
  if (d === 0 && hsh(c.ax, c.ay, c.seed + 6) > 0.5) col = shade(PURPLE, 0.85);
  if (o.visor && c.face === 'front' && c.ly >= 3 && c.ly <= 4 && c.lx >= 1 && c.lx <= c.w - 2) col = PURPLE_L;
  if (o.diamond && c.face === 'front') {
    const cx = (c.w - 1) / 2, cy = o.dy === undefined ? 4 : o.dy; const dd = Math.abs(c.lx - cx) + Math.abs(c.ly - cy);
    if (dd < 1.5) col = WHITEP; else if (Math.abs(dd - 3.5) < 0.6) col = PURPLE_L;
  }
  if (o.horns && c.face === 'top' && (c.lx < 2 || c.lx > c.w - 3)) col = PURPLE_L;
  if (o.trim && c.ly === o.trim && c.face !== 'top' && c.face !== 'bottom') col = PURPLE_L;
  return { c: col, g };
};

/* ---------------- Box painter / atlas ---------------- */
function faceRects(b) {
  const { u, v } = b, [dx, dy, dz] = b.size;
  return [
    { n: 'top', x: u + dz, y: v, w: dx, h: dz }, { n: 'bottom', x: u + dz + dx, y: v, w: dx, h: dz },
    { n: 'right', x: u, y: v + dz, w: dz, h: dy }, { n: 'front', x: u + dz, y: v + dz, w: dx, h: dy },
    { n: 'left', x: u + dz + dx, y: v + dz, w: dz, h: dy }, { n: 'back', x: u + 2 * dz + dx, y: v + dz, w: dx, h: dy },
  ];
}
function paintBox(img, glow, b, filter) {
  for (const f of faceRects(b)) for (let ly = 0; ly < f.h; ly++) for (let lx = 0; lx < f.w; lx++) {
    const ctx = { face: f.n, lx, ly, w: f.w, h: f.h, ax: f.x + lx, ay: f.y + ly, seed: b.seed, opt: b.opt };
    const r = (S[b.style])(ctx);
    if (filter && !filter(ctx)) { img.set(f.x + lx, f.y + ly, [0, 0, 0, 0]); continue; }
    img.set(f.x + lx, f.y + ly, r.c);
    if (glow && r.g) glow.set(f.x + lx, f.y + ly, r.g);
  }
}

class Model {
  constructor(name, seed) { this.name = name; this.seed = seed; this.parts = new Map(); this.order = []; this.boxes = []; }
  part(name, parent, abs, rot = [0, 0, 0]) {
    const pa = parent ? this.parts.get(parent).abs : [0, 0, 0];
    this.parts.set(name, { name, parent, abs, rel: [abs[0] - pa[0], abs[1] - pa[1], abs[2] - pa[2]], rot, boxes: [] });
    this.order.push(name); return name;
  }
  box(part, style, absFrom, size, inf = 0, opt = {}) {
    const p = this.parts.get(part); if (!p) throw new Error('no part ' + part);
    size = size.map(s => Math.max(1, Math.round(s)));
    const b = { style, from: [absFrom[0] - p.abs[0], absFrom[1] - p.abs[1], absFrom[2] - p.abs[2]], size, inf, opt, seed: this.seed + this.boxes.length * 7 };
    p.boxes.push(b); this.boxes.push(b);
  }
  // box centered at c with size
  cube(part, style, c, size, inf = 0, opt = {}) { this.box(part, style, [c[0] - size[0] / 2, c[1] - size[1] / 2, c[2] - size[2] / 2], size, inf, opt); }
  layout(W = 256) {
    const list = [...this.boxes].sort((a, b) => (b.size[1] + b.size[2]) - (a.size[1] + a.size[2]));
    let x = 0, y = 0, rowH = 0;
    for (const b of list) {
      const bw = 2 * (b.size[0] + b.size[2]), bh = b.size[1] + b.size[2];
      if (x + bw > W) { x = 0; y += rowH; rowH = 0; }
      b.u = x; b.v = y; x += bw; rowH = Math.max(rowH, bh);
    }
    this.W = W; this.H = Math.ceil((y + rowH) / 16) * 16;
  }
  paint(dir) {
    const img = new Img(this.W, this.H, [0, 0, 0, 0]), glow = new Img(this.W, this.H, [0, 0, 0, 255]);
    for (const b of this.boxes) paintBox(img, glow, { ...b, u: b.u, v: b.v });
    img.save(path.join(dir, `${this.name}.png`)); glow.save(path.join(dir, `${this.name}_glow.png`));
  }
  java() {
    const f = n => { const s = (Math.round(n * 1000) / 1000).toString(); return (s.includes('.') ? s : s + '.0') + 'F'; };
    let out = `    public static LayerDefinition ${this.name}() {\n        MeshDefinition mesh = new MeshDefinition();\n        PartDefinition root = mesh.getRoot();\n`;
    for (const n of this.order) {
      const p = this.parts.get(n);
      const parentVar = p.parent ? 'p_' + p.parent : 'root';
      let cubes = 'CubeListBuilder.create()';
      for (const b of p.boxes) cubes += `\n                .texOffs(${b.u}, ${b.v}).addBox(${f(b.from[0])}, ${f(b.from[1])}, ${f(b.from[2])}, ${f(b.size[0])}, ${f(b.size[1])}, ${f(b.size[2])}, new CubeDeformation(${f(b.inf)}))`;
      out += `        PartDefinition p_${n} = ${parentVar}.addOrReplaceChild("${n}", ${cubes},\n                PartPose.offsetAndRotation(${f(p.rel[0])}, ${f(p.rel[1])}, ${f(p.rel[2])}, ${f(p.rot[0])}, ${f(p.rot[1])}, ${f(p.rot[2])}));\n`;
    }
    out += `        return LayerDefinition.create(mesh, ${this.W}, ${this.H});\n    }\n\n`;
    // path map
    const pathOf = n => { const p = this.parts.get(n); return p.parent ? pathOf(p.parent) + '/' + n : n; };
    out += `    public static final Map<String, String> PATHS_${this.name.toUpperCase()} = Map.ofEntries(\n` + this.order.map(n => `            Map.entry("${n}", "${pathOf(n)}")`).join(',\n') + ');\n\n';
    return out;
  }
}

/* ---------------- Model builders ---------------- */
function horn(m, part, center, side, pts, sizes, style, tipStyle, k = 1) {
  pts.forEach((p, i) => {
    const s = Math.max(2, Math.round(sizes[i] * k));
    const st = (i === pts.length - 1) ? tipStyle : style;
    m.cube(part, st, [center[0] + side * p[0] * k, center[1] + p[1] * k, center[2] + p[2] * k], [s, s, s], 0);
  });
}
const HORN_PTS = [[6, 0, 0], [8.5, -2, 0], [10, -5, 0], [10, -8.5, -1], [8.5, -11.5, -2], [6, -13, -4], [4, -12.5, -6]];
const HORN_SZ = [4, 4, 4, 3.5, 3, 3, 2];

function buildP1() {
  const m = new Model('p1', 11); const rnd = rng(101);
  m.part('body', null, [0, 2, 0]);
  m.box('body', 'wool', [-9, -6, -6], [18, 16, 12], 0.5);
  m.box('body', 'woolDark', [-11, -9, -7], [22, 7, 14], 0);
  m.box('body', 'rune', [-5, -3, -8], [10, 9, 2], 0);
  for (let i = 0; i < 3; i++) m.box('body', 'stone', [-1, -13, -4 + i * 4], [2, 5, 2], 0);
  for (let i = 0; i < 16; i++) {
    const t = Math.floor(rnd() * 4), s = 3 + Math.floor(rnd() * 3);
    const x = (rnd() - 0.5) * 18, z = (rnd() - 0.5) * 10, y = -6 + rnd() * 14;
    if (t === 0) m.cube('body', 'wool', [x, -10, z], [s, s, s]);
    else if (t === 1) m.cube('body', 'wool', [-9.5, y, z], [s, s, s]);
    else if (t === 2) m.cube('body', 'wool', [9.5, y, z], [s, s, s]);
    else m.cube('body', 'wool', [x, y, 6.5], [s, s, s]);
  }
  // head
  m.part('head', 'body', [0, -8, -3]);
  m.box('head', 'face', [-5, -16, -8], [10, 9, 9], 0);
  m.box('head', 'snout', [-3, -11, -12], [6, 5, 4], 0);
  m.box('head', 'woolDark', [-6, -17, -5], [12, 3, 8], 0.2);
  m.box('head', 'woolDark', [5, -13, -4], [4, 2, 3]); m.box('head', 'woolDark', [-9, -13, -4], [4, 2, 3]);
  for (const s of [1, -1]) horn(m, 'head', [0, -12, -3], s, HORN_PTS, HORN_SZ, 'horn', 'horntip', 0.95);
  // arms
  for (const [n, s] of [['arm_l', 1], ['arm_r', -1]]) {
    m.part(n, null, [s * 12.5, -2, 0]);
    m.box(n, 'wool', [s * 12.5 - 4, -5, -4], [8, 6, 8], 0.5);
    m.box(n, 'stone', [s * 12.5 - 3, 1, -3], [6, 13, 6]);
    m.box(n, 'hoof', [s * 12.5 - 4, 14, -4], [8, 7, 8]);
  }
  for (const [n, s] of [['leg_l', 1], ['leg_r', -1]]) {
    m.part(n, null, [s * 5, 12, 0]);
    m.box(n, 'wool', [s * 5 - 3, 12, -3], [6, 6, 6], 0.3);
    m.box(n, 'stone', [s * 5 - 3, 18, -3], [6, 3, 6]);
    m.box(n, 'hoof', [s * 5 - 3.5, 21, -4.5], [7, 3, 8]);
  }
  m.layout(); return m;
}

function buildQuad(name, seed, o) {
  const m = new Model(name, seed); const rnd = rng(seed * 13);
  const K = o.k;
  const BW = Math.round(20 * K), BH = Math.round(18 * K), BL = Math.round(32 * K);
  const legTop = 8, by0 = legTop - BH;
  const woolStyle = o.dark ? 'woolDark' : 'wool';
  m.part('body', null, [0, by0 + BH / 2, 0]);
  m.box('body', woolStyle, [-BW / 2, by0, -BL / 2], [BW, BH, BL], 1);
  // mantle (shoulder mass)
  m.box('body', 'wool', [-BW / 2 - 2, by0 - 3, -BL / 2 - 1], [BW + 4, Math.round(BH * 0.75), Math.round(BL * 0.34)], 0.5);
  // spine plates
  for (let i = 0; i < 4; i++) m.box('body', 'stone', [-3, by0 - 5, -BL / 2 + 6 + i * Math.round(BL / 4.2)], [6, 3, Math.round(BL / 6)], 0.3);
  // chest rune plate
  const rw = Math.round(10 * K);
  m.box('body', 'rune', [-rw / 2, by0 + BH * 0.18, -BL / 2 - 4], [rw, Math.round(rw * 0.95), 2], 0);
  // tufts
  const nt = o.tufts;
  for (let i = 0; i < nt; i++) {
    const t = Math.floor(rnd() * 5), s = 3 + Math.floor(rnd() * 4);
    const x = (rnd() - 0.5) * BW, z = (rnd() - 0.5) * BL * 0.95, y = by0 + rnd() * BH;
    if (t <= 1) m.cube('body', woolStyle, [x, by0 - 3, z], [s, s, s]);
    else if (t === 2) m.cube('body', woolStyle, [-BW / 2 - 1.5, y, z], [s, s, s]);
    else if (t === 3) m.cube('body', woolStyle, [BW / 2 + 1.5, y, z], [s, s, s]);
    else m.cube('body', woolStyle, [x, y, BL / 2 + 1.5], [s, s, s]);
  }
  // tail
  m.part('tail', 'body', [0, by0 + 4, BL / 2]);
  m.box('tail', 'wool', [-3, by0 + 4, BL / 2], [6, 7, 6]);
  // head
  const hw = Math.round(12 * K), hh = Math.round(12 * K), hd = Math.round(12 * K);
  const hy = by0 + 1, headFront = -BL / 2 - hd + 5; // skull front z
  const skullTop = hy - hh / 2, skullBot = hy + hh / 2;
  m.part('head', 'body', [0, hy, -BL / 2 + 3]);
  m.box('head', 'face', [-hw / 2, skullTop, headFront], [hw, hh, hd], 0);
  const sw = Math.round(hw * 0.6), sh = Math.round(hh * 0.45), sd = Math.round(6 * K);
  m.box('head', 'snout', [-sw / 2, skullBot - sh, headFront - sd], [sw, sh, sd], 0);
  m.box('head', 'wool', [-hw / 2 + 1, skullBot - 1, headFront + 1], [hw - 2, 5, Math.round(hd * 0.6)], 0.5); // beard
  m.box('head', woolStyle, [-hw / 2 - 1, skullTop - 3, headFront + 2], [hw + 2, 4, hd - 2], 0.3); // forehead wool
  m.box('head', woolStyle, [hw / 2, hy - 3, headFront + 4], [5, 2, 4]); m.box('head', woolStyle, [-hw / 2 - 5, hy - 3, headFront + 4], [5, 2, 4]);
  const hornK = o.hornK;
  for (const s of [1, -1]) horn(m, 'head', [0, hy - 2, headFront + hd / 2 + 1], s, HORN_PTS.map(p => [p[0] + (hw - 10) / 2, p[1], p[2]]), HORN_SZ, 'horn', 'horntip', hornK);
  if (o.crown) {
    const cy = skullTop - 4, cz = headFront;
    m.box('head', 'gold', [-hw / 2 - 1, cy, cz - 1], [hw + 2, 3, 3]);          // front band
    m.box('head', 'gold', [-hw / 2 - 1, cy, cz + hd - 3], [hw + 2, 3, 3]);     // back band
    m.box('head', 'gold', [-hw / 2 - 1, cy, cz + 2], [3, 3, hd - 4]); m.box('head', 'gold', [hw / 2 - 2, cy, cz + 2], [3, 3, hd - 4]);
    const n = 5;
    for (let i = 0; i < n; i++) { const x = -hw / 2 + 1 + i * ((hw - 3) / (n - 1)); const hgt = i % 2 === 0 ? 8 : 5; m.box('head', 'gold', [x - 1, cy - hgt, cz - 1], [3, hgt, 3]); m.cube('head', 'horntip', [x + 0.5, cy - hgt - 1, cz + 0.5], [2, 2, 2]); }
    m.cube('head', 'glow', [0, cy + 1.5, cz - 2.5], [4, 4, 2]);
  }
  // legs
  const lw = Math.round(8 * K);
  const lx = BW / 2 - 4, fz = -BL / 2 + 7, bz = BL / 2 - 7;
  for (const [n, sx, z] of [['leg_fr', -1, fz], ['leg_fl', 1, fz], ['leg_br', -1, bz], ['leg_bl', 1, bz]]) {
    const x = sx * lx; m.part(n, null, [x, legTop, z]);
    m.box(n, woolStyle, [x - lw / 2, legTop, z - lw / 2], [lw, 9, lw], 0.6);
    m.box(n, 'stone', [x - lw / 2 + 1, legTop + 9, z - lw / 2 + 1], [lw - 2, 5, lw - 2]);
    m.box(n, 'hoof', [x - lw / 2, legTop + 14, z - lw / 2], [lw, 2, lw]);
    if (o.plates) m.box(n, 'gold', [x - lw / 2 - 1, legTop + 7, z - lw / 2 - 1], [lw + 2, 3, lw + 2]);
  }
  if (o.plates) {
    // shoulder pauldrons
    for (const s of [1, -1]) { m.box('body', 'gold', [s > 0 ? BW / 2 + 1 : -BW / 2 - 7, by0 - 2, -BL / 2 + 2], [6, 4, 10], 0.2); m.box('body', 'stone', [s > 0 ? BW / 2 + 2 : -BW / 2 - 6, by0 - 5, -BL / 2 + 3], [4, 4, 8], 0); }
    // chain necklace
    for (let i = 0; i < 7; i++) { const t = i / 6; const x = -9 + t * 18; const y = by0 + 6 + Math.sin(t * Math.PI) * 8; m.cube('body', 'chain', [x, y, -BL / 2 - 5], [3, 3, 3]); }
    m.cube('body', 'glow', [0, by0 + 15, -BL / 2 - 5], [5, 5, 3]);
  }
  if (o.halos) {
    const cz = headFront + hd / 2, cy = hy - 4;
    const ring = (nm, tilt, R, n, st, sz) => {
      m.part(nm + '_t', 'body', [0, cy, cz], tilt);
      m.part(nm, nm + '_t', [0, cy, cz]);
      for (let i = 0; i < n; i++) { const a = i / n * Math.PI * 2; m.cube(nm, st, [R * Math.cos(a), cy, cz + R * Math.sin(a)], [sz, 2, sz]); }
    };
    ring('halo_a', [1.15, 0, 0.1], 34, 34, 'glow', 6);
    ring('halo_b', [0.1, 0, -0.18], 24, 26, 'glow', 5);
    ring('halo_c', [0.45, 0, 0.9], 42, 40, 'chain', 5);
  }
  if (o.orbs) {
    const cy = by0 + BH / 2;
    m.part('orbit_a', null, [0, cy, 0]); m.part('orbit_b', null, [0, cy, 0], [0, 2.4, 0]); m.part('orbit_c', null, [0, cy, 0]);
    for (const [nm, ang] of [['orbit_a', 0], ['orbit_b', 0]]) {
      const R = 30;
      for (let i = 1; i <= 3; i++) m.cube(nm, 'chain', [8 * i + 2, cy - 6, 0], [3, 3, 3]);
      m.cube(nm, 'stone', [R, cy - 6, 0], [10, 10, 10], 0.5);
      for (const [dx, dy, dz] of [[6.5, 0, 0], [-6.5, 0, 0], [0, -6.5, 0], [0, 6.5, 0], [0, 0, 6.5], [0, 0, -6.5]]) m.cube(nm, 'gold', [R + dx, cy - 6 + dy, dz], [4, 4, 4]);
      m.cube(nm, 'glow', [R, cy - 6, 0], [4, 4, 11]);
    }
    for (let i = 0; i < 8; i++) { const a = rnd() * Math.PI * 2, r = 22 + rnd() * 24, s = 3 + Math.floor(rnd() * 3); m.cube('orbit_c', i % 2 ? 'glow' : 'stone', [r * Math.cos(a), cy - 18 + (rnd() - 0.5) * 30, r * Math.sin(a)], [s, s, s]); }
  }
  m.layout(); return m;
}

function buildSpirit() {
  const m = new Model('spirit', 77);
  m.part('body', null, [0, 18, 0]);
  m.box('body', 'ghost', [-4, 11, -6], [8, 7, 12], 0.4);
  m.part('head', 'body', [0, 13, -6]);
  m.box('head', 'ghostface', [-3, 9, -11], [6, 6, 6], 0);
  m.box('head', 'ghost', [-5, 9, -8], [2, 2, 3]); m.box('head', 'ghost', [3, 9, -8], [2, 2, 3]);
  for (const s of [1, -1]) horn(m, 'head', [0, 9, -8], s, [[3, 0, 0], [4, -2, 0], [4, -4, -1]], [2, 2, 2], 'ghost', 'horntip', 1);
  for (const [n, sx, z] of [['leg_fr', -1, -4], ['leg_fl', 1, -4], ['leg_br', -1, 4], ['leg_bl', 1, 4]]) {
    m.part(n, null, [sx * 2.5, 18, z]);
    m.box(n, 'ghost', [sx * 2.5 - 1, 18, z - 1], [2, 6, 2]);
  }
  m.layout(); return m;
}

/* ---------------- Armor ---------------- */
function armorTextures() {
  const mk = (layer) => {
    const img = new Img(64, 32, [0, 0, 0, 0]);
    const P = (u, v, dx, dy, dz, opt, filter, seed) => paintBox(img, null, { u, v, size: [dx, dy, dz], style: 'armor', opt, seed: seed || (u * 3 + v) }, filter);
    if (layer === 1) {
      P(0, 0, 8, 8, 8, { visor: true, horns: true, trim: 6 });                    // helmet
      P(32, 0, 8, 8, 8, { goldTop: true, trim: 2 }, null, 91);                    // hat overlay
      P(16, 16, 8, 12, 4, { diamond: true, dy: 4, gold: [9, 10], trim: 0 });      // chest
      P(40, 16, 4, 12, 4, { gold: [0, 3], trim: 8 });                             // arms
      P(0, 16, 4, 12, 4, { gold: [9, 11] }, c => c.ly >= 7 || c.face === 'top' || c.face === 'bottom'); // boots (lower part)
    } else {
      P(16, 16, 8, 12, 4, { gold: [0, 2], trim: 3 }, c => c.ly <= 4 || c.face === 'top');             // belt/waist
      P(0, 16, 4, 12, 4, { gold: [4, 5], diamond: true, dy: 6, trim: 8 }, c => c.ly <= 7 || c.face === 'top'); // leggings
    }
    return img;
  };
  mk(1).save(path.join(ASSETS, 'textures/models/armor/hero_layer_1.png'));
  mk(2).save(path.join(ASSETS, 'textures/models/armor/hero_layer_2.png'));
}

/* ---------------- Item icons ---------------- */
function sprite(rows, pal) {
  const img = new Img(16, 16, [0, 0, 0, 0]);
  rows.forEach((r, y) => { for (let x = 0; x < 16; x++) { const ch = r[x] || '.'; if (ch !== '.' && pal[ch]) img.set(x, y, hex(pal[ch])); } });
  return img;
}
function outline(img, col) {
  const copy = new Img(16, 16); copy.d = Buffer.from(img.d);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    if (copy.get(x, y)[3] > 0) continue;
    let near = false;
    for (let dy = -1; dy <= 1 && !near; dy++) for (let dx = -1; dx <= 1; dx++) if ((dx || dy) && copy.get(x + dx, y + dy)[3] > 0) { near = true; break; }
    if (near) img.set(x, y, col);
  }
}
const IP = { o: '#1d1428', O: '#2d2040', p: '#8f45ff', l: '#d9a6ff', w: '#ffe6ff', g: '#d9b650', G: '#8a6a1f', y: '#f2d675', k: '#0e0a14', b: '#4a3a66' };
function itemIcons() {
  const dir = path.join(ASSETS, 'textures/item');
  // helmet
  outline(sprite([
    '.l............l.', '.pl..........lp.', '.pO.........Op..', '..OO.oooooo.OO..', '..OoooggggoooO..', '..OooooyyoooooO.'.slice(0, 16), '..OoooooooooooO.'.slice(0, 16),
    '..OopooooooopoO.'.slice(0, 16), '..Oo.lllllll.oO.'.slice(0, 16), '..Oo.l.wl.wl.oO'.slice(0, 16), '..Oo........oO..', '..Oo........oO..', '..OO........OO..', '................', '................', '................'
  ], IP), hex('#0e0a14')) || 0;
}
// Cleaner explicit definitions
function drawIcons() {
  const dir = path.join(ASSETS, 'textures/item');
  const save = (name, rows, pal = IP) => { const img = sprite(rows, pal); outline(img, hex('#0e0a14')); img.save(path.join(dir, name + '.png')); };
  // Helmet
  save('hero_helmet', [
    '................',
    '..l..........l..',
    '..pl........lp..',
    '..pO..oooo..Op..',
    '...OooooooooOo..',
    '...OoggyyggoOo..',
    '..OoooooooooooO.',
    '..OopoooooooopO.',
    '..Oo.lllllll.oO.',
    '..Oo.lwwllwwlooO'.slice(0, 16),
    '..Oo.l.ll.l..oO.',
    '..Oo........oO..',
    '..OO........OO..',
    '................',
    '................',
    '................']);
  // Chestplate
  save('hero_chestplate', [
    '................',
    '.gyG..........Gyg'.slice(0, 16),
    'gyGOO.oooooo.OOGyg'.slice(0, 16),
    'gyGOoooooooooOoGyg'.slice(0, 16),
    '.GOoooopllpooooOG.'.slice(0, 16),
    '.OoooopllllpoooO.'.slice(0, 16),
    '.OooooplwwlpoooO.'.slice(0, 16),
    '.OOoooopllpooooOO'.slice(0, 16),
    '..Oooooopppoooo.O'.slice(0, 16),
    '..OoGGGGGGGGGoO.',
    '..OooooyyoooooO.',
    '..OoooooooooooO.',
    '..OooopooopoooO.',
    '..OOoooooooooOO.',
    '................',
    '................']);
  // Leggings
  save('hero_leggings', [
    '................',
    '..GGGGGGGGGGGG..',
    '..GyyyyllyyyyG..',
    '..OoooopploooO..',
    '..OooooooooooO..',
    '..Ooooo..ooooO..',
    '..Ooooo..ooooO..',
    '..Ooopo..opoooO.'.slice(0, 16),
    '..Ooooo..ooooO..',
    '..Ooooo..ooooO..',
    '..Oolll..lllooO.'.slice(0, 16),
    '..Ooooo..ooooO..',
    '..OOOOO..OOOOO..',
    '................',
    '................',
    '................']);
  // Boots
  save('hero_boots', [
    '................',
    '................',
    '................',
    '................',
    '..OOOO....OOOO..',
    '..OooO....OooO..',
    '..OopO....OpoO..',
    '..OooO....OooO..',
    '..OllO....OllO..',
    '.OOooOO..OOooOO.',
    '.OoooooO.OoooooO'.slice(0, 16),
    '.OggggggOOggggggO'.slice(0, 16),
    '.OOOOOOOOOOOOOOO'.slice(0, 16),
    '................',
    '................',
    '................']);
  // Judgment sword: diagonal blade
  {
    const img = new Img(16, 16, [0, 0, 0, 0]);
    for (let i = 0; i < 11; i++) { // blade from (4,11) to (14,1)
      const x = 4 + i, y = 11 - i;
      img.set(x, y, hex('#7b2fe0')); img.set(x + 1, y, hex('#a14bff')); img.set(x, y - 1, hex('#5a1fb0'));
      if (i % 2 === 0) img.set(x + 1, y - 1, hex('#e9c6ff'));
      img.set(x + 1, y, hex('#c58bff'));
    }
    img.set(15, 0, hex('#ffe6ff')); img.set(14, 0, hex('#d9a6ff')); img.set(15, 1, hex('#d9a6ff'));
    // guard
    for (let i = -3; i <= 3; i++) { img.set(3 + i, 12 + i + 0, hex('#d9b650')); }
    for (let i = -3; i <= 3; i++) { const x = 3 + i, y = 12 + i; img.set(x, y, hex(i === 0 ? '#f2d675' : '#b8923a')); }
    img.set(1, 10, hex('#8a6a1f')); img.set(5, 14, hex('#8a6a1f'));
    // handle
    img.set(2, 13, hex('#3a2a55')); img.set(1, 14, hex('#3a2a55')); img.set(0, 15, hex('#d9b650'));
    img.set(3, 12, hex('#e9c6ff'));
    outline(img, hex('#0e0a14'));
    img.save(path.join(dir, 'judgment.png'));
  }
  // King's horn (curved)
  save('kings_horn', [
    '................',
    '.....oooo.......',
    '...ooObbbo......',
    '..oObbbbbbo.....',
    '..oObGGbbbbo....',
    '..oOb..obbbbo...',
    '.....o.oObbbo...',
    '.......oObbbbo..',
    '.......oObbGGo..',
    '........oObbbbo.',
    '........oOGGbbo.',
    '.........oObbbo.',
    '.........oOllpo.',
    '..........ooplo.',
    '...........oow..'.slice(0, 16),
    '................']);
  // Divine core (crystal)
  save('divine_core', [
    '................',
    '.......ll.......',
    '......lwwl......',
    '.....lwwppl.....',
    '....lwwpppPl....'.replace('P', 'p'),
    '...lwppppppbl...',
    '..lppppppppbbl..'.slice(0, 16),
    '..lpppwwpppbbl..',
    '..lppwwwpppbbl..'.slice(0, 16),
    '...lpppppppbl...',
    '....lpppppbl....',
    '.....lppppl.....',
    '......lppl......',
    '.......ll.......',
    '................',
    '................'], { ...IP, P: '#8f45ff' });
}

/* ---------------- Main ---------------- */
function main() {
  const entDir = path.join(ASSETS, 'textures/entity');
  const models = [buildP1(),
    buildQuad('p2', 22, { k: 1, dark: false, tufts: 46, hornK: 1.3, crown: false, plates: false, halos: false, orbs: false }),
    buildQuad('p3', 33, { k: 1.2, dark: true, tufts: 70, hornK: 1.7, crown: true, plates: true, halos: true, orbs: true }),
    buildSpirit()];
  for (const m of models) m.paint(entDir);
  armorTextures();
  drawIcons();
  let java = `// GENERATED by tools/gen_assets.js - do not edit by hand.\npackage com.greatsheep.client.model;\n\nimport net.minecraft.client.model.geom.PartPose;\nimport net.minecraft.client.model.geom.builders.*;\nimport java.util.Map;\n\npublic final class ModelSpecs {\n    private ModelSpecs() {}\n\n`;
  for (const m of models) java += m.java();
  java += '}\n';
  fs.mkdirSync(path.dirname(JAVA), { recursive: true });
  fs.writeFileSync(JAVA, java);
  console.log('generated', models.map(m => `${m.name}:${m.W}x${m.H}(${m.boxes.length} boxes)`).join(' '));
}
main();
