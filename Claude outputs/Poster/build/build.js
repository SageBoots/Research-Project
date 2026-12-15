// A1 portrait poster "Digital History", built with pptxgenjs. All geometry in millimetres.
const fs = require('fs');
const P = require('path');
const pptxgen = require('pptxgenjs');

const D = JSON.parse(fs.readFileSync(P.join(__dirname, 'poster_data.json'), 'utf8'));
const BANNER = process.env.BANNER || P.join(__dirname, 'img', 'banner_64er.png');   // the 64'er banner
const OUT = process.env.OUT || P.join(__dirname, 'Digital_History_A1_poster.pptx');

const W = 594, H = 841, M = 12, G = 8;
const CW = (W - 2 * M - 2 * G) / 3;
const COLX = [M, M + CW + G, M + 2 * (CW + G)];
const I = v => v / 25.4;                             // mm -> inches

const C = {
  bar: '4472C4', navy: '1F3864', ink: '1E2430', text: '2B3240', muted: '5B6475', faint: '8A93A3',
  grid: 'D3D8E2', card: 'FFFFFF', cardLine: 'C9D3E6', soft: 'EEF3FB', red: 'E02020',
  orange: 'E8590C', orangeTint: 'FFE8D6', good: '2F9E44', bad: 'C92A2A', c64bg: '40318D', c64fg: 'D8D4FF',
};
const FONT = 'Arial', MONO = 'Courier New';

// one distinct hue per category on the poster (the app pairs six hues with dash patterns instead)
const CAT = {
  Application: { color: 'E87BA4' }, Floppy: { color: '2A78D6' }, Games: { color: 'EDA100' },
  Graphic: { color: '1BAF7A' }, Hardware: { color: '6B4BC8' }, Music: { color: '7C9A00' },
  Printer: { color: 'D9480F' }, Programming: { color: '8C564B' }, Utility: { color: '1597A8' },
};

const pres = new pptxgen();
pres.defineLayout({ name: 'A1_PORTRAIT', width: I(W), height: I(H) });
pres.layout = 'A1_PORTRAIT';
pres.title = 'Digital History';
pres.author = 'Boloka Kgopodithate';
const S = pres.addSlide();
S.background = { color: 'F5F7FC' };                  // replaced by the template's gradient afterwards

// ---------------------------------------------------------------- helpers
function rect(x, y, w, h, o = {}) {
  const opt = { x: I(x), y: I(y), w: I(w), h: I(h) };
  if (o.fill) opt.fill = { color: o.fill, transparency: o.fillT || 0 }; else opt.fill = { type: 'none' };
  if (o.line) opt.line = { color: o.line, width: o.lw || 1, dashType: o.dash || 'solid' };
  else opt.line = { type: 'none' };
  if (o.name) opt.objectName = o.name;
  let shape = pres.shapes.RECTANGLE;
  if (o.radius) { shape = pres.shapes.ROUNDED_RECTANGLE; opt.rectRadius = I(o.radius); }
  if (o.oval) shape = pres.shapes.OVAL;
  S.addShape(shape, opt);
}
function oval(cx, cy, r, o = {}) { rect(cx - r, cy - r, 2 * r, 2 * r, Object.assign({}, o, { oval: true })); }

function text(x, y, w, h, content, o = {}) {
  const opt = {
    x: I(x), y: I(y), w: I(w), h: I(h), fontFace: o.font || FONT, fontSize: o.size || 16,
    color: o.color || C.text, bold: !!o.bold, italic: !!o.italic, align: o.align || 'left',
    valign: o.valign || 'top', margin: o.margin == null ? 0 : o.margin, isTextBox: true,
    lineSpacingMultiple: o.ls || 1.0, fit: 'none', wrap: o.wrap === false ? false : true,
  };
  if (o.fill) opt.fill = { color: o.fill };
  if (o.para) opt.paraSpaceAfter = o.para;
  if (o.name) opt.objectName = o.name;
  if (o.charSpacing) opt.charSpacing = o.charSpacing;
  let runs = content;
  if (typeof content === 'string') runs = [{ text: content, options: {} }];
  runs = runs.map(r => (typeof r === 'string' ? { text: r, options: {} } : { text: r.text, options: Object.assign({}, r.options || {}) }));
  S.addText(runs, opt);
}
const run = (t, o = {}) => ({ text: t, options: o });

// polyline / polygon / multi-segment path as one custom-geometry shape; pts in mm
// segs: array of arrays of [x,y]; each segment starts with a moveTo
function path(segs, o = {}) {
  if (!Array.isArray(segs[0][0])) segs = [segs];
  let x0 = Infinity, y0 = Infinity, x1 = -Infinity, y1 = -Infinity;
  segs.forEach(s => s.forEach(([x, y]) => { x0 = Math.min(x0, x); y0 = Math.min(y0, y); x1 = Math.max(x1, x); y1 = Math.max(y1, y); }));
  const pad = 0.3; x0 -= pad; y0 -= pad; x1 += pad; y1 += pad;
  const points = [];
  segs.forEach(s => {
    s.forEach(([x, y], k) => points.push(k === 0 ? { x: I(x - x0), y: I(y - y0), moveTo: true } : { x: I(x - x0), y: I(y - y0) }));
    if (o.close) points.push({ close: true });
  });
  const opt = { x: I(x0), y: I(y0), w: I(x1 - x0), h: I(y1 - y0), points };
  opt.fill = o.fill ? { color: o.fill, transparency: o.fillT || 0 } : { type: 'none' };
  opt.line = o.line ? { color: o.line, width: o.lw || 1, dashType: o.dash || 'solid' } : { type: 'none' };
  if (o.endArrow) opt.line.endArrowType = o.endArrow;
  if (o.name) opt.objectName = o.name;
  S.addShape(pres.shapes.CUSTOM_GEOMETRY, opt);
}
const seg = (x1, y1, x2, y2, o = {}) => path([[x1, y1], [x2, y2]], o);

function card(x, y, w, h, title, o = {}) {
  rect(x, y, w, h, { fill: C.card, line: C.cardLine, lw: 0.75, name: 'card ' + title });
  rect(x, y, w, 12, { fill: C.bar, name: 'header ' + title });
  const runs = [run(title, { bold: true })];
  if (o.sub) runs.push(run('   ' + o.sub, { size: o.subSize || 17, bold: false, color: 'DCE6F7' }));
  text(x + 4, y, w - 8, 12, runs, { size: o.hsize || 26, color: 'FFFFFF', valign: 'middle', wrap: false, name: 'header text ' + title });
}
function tag(cx, cy, label, o = {}) {
  const r = o.r || 3.6;
  oval(cx, cy, r, { fill: o.fill || C.red });
  text(cx - r, cy - r, 2 * r, 2 * r, label, { size: o.size || 15, bold: true, color: 'FFFFFF', align: 'center', valign: 'middle' });
}

// radar geometry: spoke i (1..60) starts at the top and runs clockwise
const ang = i => (-90 + (i - 1) * 6) * Math.PI / 180;
const pt = (cx, cy, r, i) => [cx + r * Math.cos(ang(i)), cy + r * Math.sin(ang(i))];
const clip = v => Math.max(0, Math.min(1, v == null ? 0 : v));
function radarFrame(cx, cy, R, o = {}) {
  [0.25, 0.5, 0.75, 1].forEach(f => oval(cx, cy, R * f, { line: f === 1 ? '9AA3B5' : C.grid, lw: f === 1 ? 1 : 0.75 }));
  path(D.spokes.map(s => [[cx, cy], pt(cx, cy, R, s.i)]), { line: C.grid, lw: 0.5, name: 'spokes' });
}
function radarShape(cx, cy, R, values, o) {
  path(values.map((v, k) => pt(cx, cy, R * clip(v), k + 1)), Object.assign({ close: true }, o));
}

// ---------------------------------------------------------------- title + source (row 1)
const SI = JSON.parse(fs.readFileSync(P.join(__dirname, 'si_data.json'), 'utf8'));
const OV = JSON.parse(fs.readFileSync(P.join(__dirname, 'img', 'si_overview.json'), 'utf8'));
const ROW1 = { y: 12, h: 52 };
{
  const x = M, w = 2 * CW + G, y = ROW1.y, h = ROW1.h;
  rect(x, y, w, h, { fill: C.card, line: C.cardLine, lw: 0.75, name: 'title card' });
  rect(x, y, 5, h, { fill: C.bar });
  text(x + 11, y + 1.5, 270, 28, 'Digital History', { size: 78, bold: true, color: C.navy, valign: 'middle', name: 'title' });
  S.addImage({ path: P.join(__dirname, 'img', 'up-000.png'), x: I(x + w - 89), y: I(y + 5), w: I(84), h: I(84 * 185 / 640), altText: 'University of Pretoria logo' });
  text(x + 11, y + 29.5, w - 18, 9.5, 'Can a computer tell what an old home-computer program does, just by measuring its code?',
    { size: 23, bold: true, color: C.ink, valign: 'middle' });
  text(x + 11, y + 39.5, w - 18, 11, [
    run('Stylistic feature analysis of Commodore 64 BASIC', { bold: true, color: C.bar }),
    run('  ·  building on automatic software categorisation [1–4] and code stylometry [5]', { color: C.bar, breakLine: true }),
    run('Boloka Kgopodithate (u20456213)  ·  Supervisors: Stefan Gruner and Seani Rananga  ·  Department of Computer Science, University of Pretoria  ·  COS700'),
  ], { size: 13.5, color: C.muted, ls: 1.0 });
}
{
  const x = COLX[2], w = CW, y = ROW1.y, h = ROW1.h;
  card(x, y, w, h, '1 · Where the programs come from', { hsize: 23 });
  const bh = h - 15.5, by = y + 13.8;
  let bw = 96;
  if (BANNER && fs.existsSync(BANNER)) {
    const sz = require('child_process').execSync(`python3 -c "from PIL import Image;im=Image.open('${BANNER}');print(im.size[0],im.size[1])"`).toString().trim().split(' ').map(Number);
    let ww = bw, hh = bw * sz[1] / sz[0];
    if (hh > bh) { hh = bh; ww = bh * sz[0] / sz[1]; }
    bw = ww;
    S.addImage({ path: BANNER, x: I(x + 3), y: I(by + (bh - hh) / 2), w: I(ww), h: I(hh), altText: "64'er Magazin banner" });
  } else {
    rect(x + 3, by, bw, bh, { fill: 'F1F3F7', line: '9AA3B5', lw: 1, dash: 'dash', name: 'BANNER PLACEHOLDER' });
    text(x + 3, by, bw, bh, "[ 64'er banner ]", { size: 15, italic: true, color: C.faint, align: 'center', valign: 'middle' });
  }
  const tx = x + 3 + bw + 4;
  text(tx, by, x + w - 3 - tx, bh, [
    run("Type-in listings from ", {}), run("64'er Magazin", { bold: true }), run(" (1984–86), archived at 64er-magazin.de [6], a staple of 1980s hobbyist computing [7]", { breakLine: true }),
    run('134 programs · 9 categories · 110 articles · 29 issues', { bold: true, color: C.navy }),
  ], { size: 13.5, ls: 1.02, valign: 'middle', para: 4 });
}

// ---------------------------------------------------------------- code: the whole program, then lines 10-24 (row 2)
const ROW2 = { y: 70, h: 108 };
{
  const x = M, w = W - 2 * M, y = ROW2.y, h = ROW2.h;
  card(x, y, w, h, '2 · A real program from the collection, and what gets measured');
  // --- the whole program, zoomed out
  const ox = x + 5, oy = y + 26, ow = OV.W, oh = OV.H;
  text(ox, y + 13.5, ow + 4, 6.5, [run('Space Invader', { bold: true, color: C.navy }), run(" (64'er 7/84) [8]: all " + OV.lines + ' lines', { bold: true, color: C.ink })],
    { size: 15, valign: 'middle', wrap: false });
  rect(ox, y + 20.6, 3.4, 3.4, { fill: 'D8D4FF', line: C.c64bg, lw: 1 });
  rect(ox + 40, y + 20.6, 3.4, 3.4, { fill: '867AD6', line: C.c64bg, lw: 1 });
  text(ox + 4.6, y + 19.8, 30, 5, OV.code_lines + ' lines of BASIC', { size: 12.5, color: C.text, valign: 'middle', wrap: false });
  text(ox + 44.6, y + 19.8, 60, 5, OV.data_lines + ' lines of DATA (machine code)', { size: 12.5, color: C.text, valign: 'middle', wrap: false });
  S.addImage({ path: P.join(__dirname, 'img', 'si_overview.png'), x: I(ox), y: I(oy), w: I(ow), h: I(oh), altText: 'Space Invader, all lines zoomed out' });
  rect(ox - 1, oy - 1, ow + 2, oh + 2, { line: C.red, lw: 2.5, name: 'red box 1 size' });
  tag(ox + ow + 1, oy - 1, '1', { r: 3.4, size: 14 });
  // the cut-out: lines 10-24, the first 15 rows of the first column
  const cutH = 15 * OV.row_h, cutW = OV.col_w + 0.6;
  rect(ox + 0.1, oy + 0.1, cutW, cutH, { line: 'FFD43B', lw: 2.25, name: 'cut-out' });

  // --- lines 10-24, up close
  const zx = ox + ow + 9, zy = y + 14, zw = 236, zh = h - 16;
  const L = ['10 REM *** SPACE INVADER ***', '11 REM *** AUTHOR: GUNTHER KNOEPFLE ***', '12 GOSUB58', '13 NACHLADEN=10', '14 INVADERSPEED=4',
    '15 ABWEHRSTAERKE=0', '16 FIRESPEED=4', '17 DELAY=0', '18 VERZOEG=0', '19 MOVEBRK=1:ETFIRE=1',
    '20 BA=20182:POKEBA,NA:POKEBA+1,MO:POKEBA+2,AB:POKEBA+3,FI:POKEBA+4,IN', '21 GOSUB55:POKE52802,1:POKE52804,1:POKE52806,0',
    '22 POKEBA+5,ET:POKEBA+6,DE:POKEBA+7,VE', '23 ZR=0:ZH=0:POKE52800,0:GOSUB40', '24 POKE53281,14:SYS30000:POKE54276,0:IFPEEK(53241)GOTO47'];
  // zoom lines from the cut-out to the panel
  seg(ox + cutW, oy + 0.1, zx, zy, { line: 'FFD43B', lw: 1.5, dash: 'dash' });
  seg(ox + cutW, oy + cutH, zx, zy + zh, { line: 'FFD43B', lw: 1.5, dash: 'dash' });
  rect(zx, zy, zw, zh, { fill: C.c64bg, line: 'FFD43B', lw: 3, name: 'C64 screen, lines 10-24' });
  text(zx + zw - 74, zy + 1.6, 70, 5, 'LINES 10–24, UP CLOSE', { font: MONO, size: 12, bold: true, color: 'FFD43B', align: 'right' });
  const fs_ = 14, cw = 0.6 * fs_ * 25.4 / 72, pitch = 5.4, tx = zx + 8.5, ty = zy + 3.2;
  L.forEach((l, k) => text(tx, ty + k * pitch - 0.45, cw * 72, pitch, l, { font: MONO, size: fs_, bold: true, color: C.c64fg, valign: 'middle', wrap: false, name: 'code line ' + k }));
  const box = (k, from, len, n, o = {}) => {
    rect(tx + from * cw - 0.7, ty + k * pitch + 0.3, len * cw + 1.4, pitch - 0.45, { line: C.red, lw: o.lw || 2.25, name: 'red box ' + n });
  };
  const find = (k, s) => { const c = L[k].indexOf(s); if (c < 0) throw new Error('not found ' + s); return c; };
  const leftTag = (k, n) => tag(zx + 4.2, ty + k * pitch + pitch / 2, String(n), { r: 2.6, size: 11.5 });
  // 2 comments, 3 subroutines, 4 chip addresses, 5 machine code
  box(0, 3, L[0].length - 3, 2); box(1, 3, L[1].length - 3, 2); leftTag(0, 2); leftTag(1, 2);
  [[2, 'GOSUB58'], [11, 'GOSUB55'], [13, 'GOSUB40']].forEach(([k, s]) => { box(k, find(k, s), s.length, 3); leftTag(k, 3); });
  const under = (k, from, len, n) => tag(tx + (from + len / 2) * cw, ty + (k + 1) * pitch + 2.4, String(n), { r: 2.6, size: 11.5 });
  [['POKE53281,14', 4], ['SYS30000', 5], ['POKE54276,0', 4]].forEach(([s, n]) => { const c = find(14, s); box(14, c, s.length, n); under(14, c, s.length, n); });

  // --- what is measured
  const fx = zx + zw + 6, fw = x + w - 4 - fx, top = y + 14.5, itemH = (h - 16) / 5;
  const feats = [
    ['1', 'Size', 'spoke 41', OV.lines + ' lines: ' + OV.code_lines + ' of BASIC, ' + OV.data_lines + ' of DATA, machine code typed in as numbers (76% of all tokens)'],
    ['2', 'Comments (REM)', 'spoke 38', 'only 4 remarks in ' + OV.lines + ' lines: 0.005 per line'],
    ['3', 'Subroutines (GOSUB)', 'spoke 43', '3 different subroutines, at lines 40, 55 and 58'],
    ['4', 'Hardware chips', 'spokes 47, 56, 57', 'POKEs to the video chip (53281, background colour) and the sound chip (54276); the timer chip is used later'],
    ['5', 'Machine code (SYS)', 'spoke 44', 'SYS 30000 starts the machine code that the DATA lines put into memory'],
  ];
  feats.forEach((f, k) => {
    const yy = top + k * itemH;
    tag(fx + 4.2, yy + 4.3, f[0], { r: 4.2, size: 17 });
    text(fx + 11, yy, fw - 11, 8.6, [run(f[1], { bold: true, color: C.ink }), run('   → ' + f[2], { color: C.red, bold: true, size: 13 })], { size: 17, valign: 'middle' });
    text(fx + 11, yy + 8.4, fw - 11, itemH - 8.4, f[3], { size: 13.5, color: C.text, ls: 0.98 });
  });
}

// ---------------------------------------------------------------- pipeline (row 3)
const ROW3 = { y: 184, h: 54 };
{
  const x = M, w = W - 2 * M, y = ROW3.y, h = ROW3.h;
  card(x, y, w, h, '3 · How the computer reads a listing');
  const gap = 8.5, tokW = 118, n = 7;
  const bw = (w - 8 - 6 * gap - tokW) / 6, by = y + 14, bh = h - 16;
  const steps = [
    ['The listing', [run('24 POKE53281,14:', { fontFace: MONO, bold: true, color: C.navy, size: 13.5, breakLine: true }),
                     run('SYS30000:…', { fontFace: MONO, bold: true, color: C.navy, size: 13.5, breakLine: true }), run('plain text, as typed in')]],
    ['Lexer', [run('cuts every line into tokens, spotting keywords the way the C64 itself does')]],
    ['Tokens', null],
    ['Parser', [run('works out the structure: which loop sits inside which, where jumps land [9]')]],
    ['60 measurements', [run('counts and ratios such as comments per line, chip addresses, DATA share')]],
    ['Radar chart', [run('every measurement scaled from 0% to 100% against all 134 programs')]],
    ['Prediction', [run('the closest category average wins: '), run('Games, 69%', { bold: true, color: C.navy })]],
  ];
  let cx = x + 4;
  steps.forEach((s, k) => {
    const ww = s[0] === 'Tokens' ? tokW : bw;
    rect(cx, by, ww, bh, { fill: k === 2 ? 'FFFFFF' : C.soft, line: C.bar, lw: 1.5, radius: 2.5, name: 'pipeline ' + s[0] });
    text(cx + 3, by + 1.2, ww - 6, 7.5, s[0], { size: 18.5, bold: true, color: C.navy, align: 'center', valign: 'middle' });
    if (s[1]) text(cx + 2.5, by + 9, ww - 5, bh - 10, s[1], { size: 15, align: 'center', valign: 'middle', ls: 1.0 });
    if (s[0] === 'Tokens') {
      const toks = [['24', 'L'], ['POKE', 'K'], ['53281', 'N'], [',', 'S'], ['14', 'N'], [':', 'S'], ['SYS', 'K'], ['30000', 'N']];
      const tc = { L: '7048E8', K: '2A78D6', V: '2F9E44', S: '868E96', N: 'E8590C' };
      const tw = [9, 14, 17.5, 6, 9, 6, 11, 17.5], tg = 1.3, total = tw.reduce((a, b) => a + b, 0) + tg * 7;
      let tx = cx + (ww - total) / 2;
      toks.forEach((t, j) => {
        rect(tx, by + 9.6, tw[j], 8.4, { fill: tc[t[1]], radius: 1.2 });
        text(tx, by + 9.6, tw[j], 8.4, t[0], { font: MONO, size: 14, bold: true, color: 'FFFFFF', align: 'center', valign: 'middle', wrap: false });
        tx += tw[j] + tg;
      });
      const leg = [['L', 'line number'], ['K', 'keyword'], ['N', 'number'], ['S', 'symbol']];
      const lxs = [6, 37, 63, 87];
      leg.forEach(([k2, name], j) => {
        const xx = cx + lxs[j], yy = by + 20.5;
        rect(xx, yy + 1.1, 3.3, 3.3, { fill: tc[k2], radius: 0.6 });
        text(xx + 4.4, yy, 24, 5.6, name, { size: 12.5, color: C.text, valign: 'middle', wrap: false });
      });
      text(cx + 3, by + bh - 9, ww - 6, 7, 'Space Invader has 10,072 tokens', { size: 13, italic: true, color: C.muted, align: 'center', valign: 'middle' });
    }
    if (k < n - 1) {
      const ax = cx + ww + 1, ay = by + bh / 2;
      S.addShape(pres.shapes.RIGHT_ARROW, { x: I(ax), y: I(ay - 4), w: I(gap - 2), h: I(8), fill: { color: C.bar }, line: { type: 'none' } });
    }
    cx += ww + gap;
  });
}

// ---------------------------------------------------------------- central radar (rows 4-6): 30 spokes, small charts above and below
const RAD = { y: 244, h: 264 };
{
  const x = M, w = W - 2 * M, y = RAD.y, h = RAD.h;
  card(x, y, w, h, '4 · Nine kinds of program, thirty measurements', { sub: 'a radar (star) chart [10]' });
  // the 29 measurements that best tell the kinds apart (eta squared), plus 41 (DATA share, used in sections 2 and 5)
  const byEta = D.spokes.slice().sort((p, q) => q.eta - p.eta);
  const keep = byEta.slice(0, 29).map(s => s.i);
  if (!keep.includes(41)) keep.push(41);
  keep.sort((p, q) => p - q);
  const KS = keep.map(i => D.spokes[i - 1]);
  const nK = KS.length;
  const angK = k => (-90 + k * 360 / nK) * Math.PI / 180;
  const ptK = (cx, cy, r, k) => [cx + r * Math.cos(angK(k)), cy + r * Math.sin(angK(k))];
  const shapeK = (cx, cy, R, vals, o) => path(vals.map((v, k) => ptK(cx, cy, R * clip(v), k)), Object.assign({ close: true }, o));
  const counts = D.categories.map(c => D.counts[c]), N = counts.reduce((p, q) => p + q, 0);
  const overall = KS.map(s => s.centroid.reduce((t, v, k) => t + v * counts[k], 0) / N);
  text(x + 6, y + 13, w - 12, 7, [
    run('30 of the 60 measurements: ', { bold: true, color: C.navy }),
    run('the 29 with the largest effect size η² [11], a simple relevance ranking [12], plus the DATA share (41) from sections 2 and 5. The weakest 30 are left out; the predictor still uses all 60.'),
  ], { size: 14, align: 'center', valign: 'middle' });

  const short = {
    1: 'Usual step between line numbers', 2: 'Breaks in the line-number step', 3: 'Everyday BASIC commands', 4: 'Machine-specific commands',
    5: 'Machine-specific share of commands', 6: 'Loop length (statements)', 7: 'Loops inside loops (depth)', 8: 'Choices per IF chain',
    9: 'Jump distance (lines)', 10: 'Loops per line', 11: 'IF decisions per line', 12: 'Jump targets per line', 13: 'Multiplication  *',
    14: 'Addition  +', 15: 'Subtraction  −', 16: 'Equals signs  =', 17: 'Powers  ^', 18: 'Division  /', 19: 'Numbers written in the code',
    20: 'Numbers with decimals', 21: 'Negative numbers', 22: 'Repeated line numbers (errors)', 23: 'Comment length', 24: 'Spaces between words',
    25: 'Long runs of blanks', 26: 'Tabs', 27: 'Indented lines', 28: 'Spaces around + − = …', 29: 'Variable use', 30: 'Text-variable use ($)',
    31: 'Variety of variable names', 32: 'Text-variable names ($)', 33: 'Quoted text in the code', 34: 'Text length (average)', 35: 'Shortest text',
    36: 'Longest text', 37: 'Graphics characters (PETSCII)', 38: 'Comments per line (REM)', 39: 'Disk & printer commands', 40: 'Statements packed per line  :',
    41: 'Share of DATA tables', 42: 'Numbers in DATA', 43: 'Subroutines (GOSUB)', 44: 'Direct memory access (POKE…)', 45: 'Interrupt vectors',
    46: 'Zero-page pointers', 47: 'Video chip addresses (VIC-II)', 48: 'Hex number decoding', 49: 'BCD number conversion', 50: 'Self-erasing code',
    51: 'I ↔ YOU word swapping', 52: 'Counting DATA before DIM', 53: 'Typewriter text with sound', 54: 'Screen-neighbour offsets 39/40/41',
    55: 'RESTORE:RUN restart', 56: 'Sound chip (SID)', 57: 'Timer & I/O chip (CIA)', 58: 'Checksum DATA loader', 59: 'Word-wrap buffer (MID$)', 60: 'User port access',
  };
  const tiny = { 47: 'video chip', 56: 'sound chip', 57: 'timer chip', 60: 'user port', 39: 'disk & printer commands', 51: 'I ↔ YOU swapping',
    12: 'jump targets', 43: 'subroutines', 32: 'text-variable names', 30: 'text variables', 5: 'machine-specific commands', 35: 'shortest text',
    52: 'counting DATA before DIM', 42: 'numbers in DATA', 20: 'numbers with decimals', 34: 'text length', 1: 'line-number step', 29: 'variable use',
    28: 'spaces around operators', 38: 'comments', 31: 'variety of variable names', 41: 'DATA tables', 36: 'longest text', 33: 'quoted text',
    10: 'loops per line', 11: 'IF decisions', 16: 'equals signs', 21: 'negative numbers', 40: 'statements per line', 44: 'POKE / PEEK / SYS' };

  // --- small charts: each kind on its own, the average of all programs dotted grey
  const slotW = (w - 8) / 5;
  const mini = (k, sx, sy, sh) => {
    const cat = D.categories[k], col = CAT[cat].color;
    const r = 20, mcx = sx + 24, mcy = sy + sh / 2;
    [0.5, 1].forEach(f => oval(mcx, mcy, r * f, { line: f === 1 ? 'B4BCCB' : C.grid, lw: f === 1 ? 0.9 : 0.6 }));
    shapeK(mcx, mcy, r, KS.map(s => s.centroid[k]), { fill: col, fillT: 45, line: col, lw: 2, name: 'small chart ' + cat });
    shapeK(mcx, mcy, r, overall, { line: '6B7385', lw: 1, dash: 'sysDot', name: 'all programs ' + cat });
    // what lifts this kind most above the average of all programs (in the predictor's spread units)
    const lift = KS.map((s, j) => ({ i: s.i, z: (s.centroid[k] - overall[j]) / s.scale })).sort((p, q) => q.z - p.z).slice(0, 2);
    const tx = sx + 48;
    rect(tx, sy + 6.2, 3.2, 7.6, { fill: col });
    text(tx + 5, sy + 5, slotW - 53, 10, [run(cat, { bold: true, color: C.ink }), run('  ' + D.counts[cat], { color: C.muted, size: 13 })], { size: 19, valign: 'middle', wrap: false });
    text(tx, sy + 16, slotW - 50, sh - 18, [run('Most above average: ', { color: C.muted }), run(lift.map(l => tiny[l.i] || short[l.i]).join(', '), { bold: true, color: C.text })],
      { size: 13, ls: 1.0 });
  };
  const rowA = { y: y + 21.5, h: 46 }, rowB = { y: y + h - 49, h: 46 };
  for (let k = 0; k < 5; k++) mini(k, x + 4 + k * slotW, rowA.y, rowA.h);
  for (let k = 5; k < 9; k++) mini(k, x + 4 + (k - 5) * slotW, rowB.y, rowB.h);
  {
    const bx = x + 4 + 4 * slotW + 2, bw = slotW - 4;
    rect(bx, rowB.y + 1, bw, rowB.h - 2, { fill: C.soft, radius: 2.5, name: 'how to read' });
    text(bx + 4, rowB.y + 2, bw - 8, rowB.h - 4, [
      run('How to read it: ', { bold: true, color: C.navy }), run('each spoke is one measurement, from 0% at the centre (as low as almost any program in the collection) to 100% at the rim (as high as almost any). '),
      run('Big chart: ', { bold: true }), run('all nine kinds on top of each other. '), run('Small charts: ', { bold: true }), run('one kind each; grey dots = the average of all 134 programs.'),
    ], { size: 12.5, valign: 'middle', ls: 1.0 });
  }
  // separators between the rows of small charts and the big chart
  seg(x + 6, rowA.y + rowA.h + 0.8, x + w - 6, rowA.y + rowA.h + 0.8, { line: C.grid, lw: 0.75 });
  seg(x + 6, rowB.y - 0.8, x + w - 6, rowB.y - 0.8, { line: C.grid, lw: 0.75 });

  // --- the big chart: all nine together
  const top = rowA.y + rowA.h + 8, bot = rowB.y - 8, half = nK / 2, pitch = (bot - top) / (half - 1);
  const cx = W / 2, cy = (top + bot) / 2, R = (bot - top) / 2 - 1;
  [0.25, 0.5, 0.75, 1].forEach(f => oval(cx, cy, R * f, { line: f === 1 ? '9AA3B5' : C.grid, lw: f === 1 ? 1 : 0.75 }));
  path(KS.map((s, k) => [[cx, cy], ptK(cx, cy, R, k)]), { line: C.grid, lw: 0.6, name: 'spokes' });
  [25, 50, 75, 100].forEach(p => text(cx + 1.2, cy - R * p / 100 - 4.8, 14, 4.6, p + '%', { size: 11, color: C.muted }));
  // fills first (light), then outlines, the bigger categories last so they sit on top
  const order = D.categories.map((c, k) => k).sort((p, q) => counts[p] - counts[q]);
  order.forEach(k => shapeK(cx, cy, R, KS.map(s => s.centroid[k]), { fill: CAT[D.categories[k]].color, fillT: 80, name: 'fill ' + D.categories[k] }));
  order.forEach(k => shapeK(cx, cy, R, KS.map(s => s.centroid[k]), { line: CAT[D.categories[k]].color, lw: 2.75, name: 'centroid ' + D.categories[k] }));

  // labels: right column the first 15 spokes top to bottom, left column the last 15 bottom to top
  const LW = 150, rx = W - M - 3 - LW, lx = M + 3;
  const leadR = [], leadL = [];
  KS.forEach((s, k) => {
    const right = k < half, row = right ? k : nK - 1 - k;
    const yy = top + row * pitch, nw = 9;
    if (right) {
      text(rx, yy - pitch / 2, nw, pitch, String(s.i), { size: 18, bold: true, color: C.bar, align: 'right', valign: 'middle', wrap: false, name: 'spoke number ' + s.i });
      text(rx + nw + 2.4, yy - pitch / 2, LW - nw - 3, pitch, short[s.i], { size: 18, color: C.text, valign: 'middle', wrap: false, name: 'spoke label ' + s.i });
    } else {
      text(lx + LW - nw, yy - pitch / 2, nw, pitch, String(s.i), { size: 18, bold: true, color: C.bar, align: 'left', valign: 'middle', wrap: false, name: 'spoke number ' + s.i });
      text(lx, yy - pitch / 2, LW - nw - 2.4, pitch, short[s.i], { size: 18, color: C.text, align: 'right', valign: 'middle', wrap: false, name: 'spoke label ' + s.i });
    }
    const tip = ptK(cx, cy, R + 1.5, k), out = ptK(cx, cy, R + 6, k);
    (right ? leadR : leadL).push([tip, out, [right ? rx - 2.5 : lx + LW + 2.5, yy]]);
  });
  path(leadR, { line: 'A3ABBA', lw: 0.7, name: 'leaders right' });
  path(leadL, { line: 'A3ABBA', lw: 0.7, name: 'leaders left' });
}

// ---------------------------------------------------------------- prediction (row 7), in the normalised view
const PRED = { y: 514, h: 152 };
{
  const x = M, w = W - 2 * M, y = PRED.y, h = PRED.h;
  card(x, y, w, h, '5 · Guessing the category of Space Invader', { sub: 'nearest shrunken centroids [13]' });
  const gi = SI.categories.indexOf('Games');
  const Z0 = -2, Z1 = 3, zr = z => z == null ? 0 : Math.max(0, Math.min(1, (z - Z0) / (Z1 - Z0)));
  const sp = i => SI.spokes[i - 1];
  const BLUE = '2A78D6';
  // --- column 1: Space Invader over the Games average, normalised
  const c1x = COLX[0], c1w = CW;
  text(c1x + 3, y + 13.6, c1w - 6, 7, [run('Space Invader', { bold: true, color: BLUE }), run(' over the '), run('Games average', { bold: true, color: 'B57A00' })],
    { size: 15.5, align: 'center', valign: 'middle' });
  text(c1x + 3, y + 20, c1w - 6, 5.5, 'normalised view', { size: 13, italic: true, bold: true, color: C.muted, align: 'center', valign: 'middle' });
  const rcx = c1x + c1w / 2, rcy = y + 74, R = 46;
  [-1, 0, 1, 2].forEach(z => oval(rcx, rcy, R * zr(z), { line: z === 0 ? '6B7385' : C.grid, lw: z === 0 ? 1.5 : 0.75, dash: z === 0 ? 'dash' : 'solid' }));
  oval(rcx, rcy, R, { line: '9AA3B5', lw: 1 });
  path(SI.spokes.map(s => [[rcx, rcy], pt(rcx, rcy, R, s.i)]), { line: C.grid, lw: 0.5, name: 'spokes' });
  radarShape(rcx, rcy, R, SI.spokes.map(s => zr(s.zc[gi])), { fill: 'EDA100', fillT: 70, line: 'EDA100', lw: 2.5, dash: 'lgDashDotDot', name: 'Games average (normalised)' });
  radarShape(rcx, rcy, R, SI.spokes.map(s => zr(s.z)), { fill: BLUE, fillT: 88, line: BLUE, lw: 2.5, name: 'Space Invader (normalised)' });
  [[0, 'average'], [1, '+1'], [2, '+2']].forEach(([z, l]) => text(rcx + 0.8, rcy - R * zr(z) - 4.4, z === 0 ? 15.5 : 5, 4.2, l, { size: 10.5, bold: z === 0, color: C.muted, fill: 'FFFFFF', wrap: false }));
  const calls = [['A', 56], ['B', 47], ['C', 34], ['D', 41]];
  calls.forEach(([L, i]) => { const [px, py] = pt(rcx, rcy, R + 6.2, i); tag(px, py, L, { r: 3.5, size: 14.5, fill: C.navy }); });
  text(c1x + 3, y + h - 24, c1w - 6, 23, [
    run('Dashed ring', { bold: true }), run(' = the average program; each ring = one typical spread.', { breakLine: true }),
    run('A', { bold: true, color: C.navy }), run(' sound chip, '), run('B', { bold: true, color: C.navy }), run(' video chip, '),
    run('C', { bold: true, color: C.navy }), run(' long texts: closer to Games than to any other kind. '),
    run('D', { bold: true, color: C.navy }), run(' all that DATA: further from Games.'),
  ], { size: 13, align: 'center', valign: 'middle', ls: 1.02 });

  // --- column 2: the four steps
  const c2x = COLX[1], c2w = CW;
  const step = (n, yy, title, body, hh) => {
    tag(c2x + 4.5, yy + 4.2, String(n), { r: 4.2, size: 16, fill: C.bar });
    text(c2x + 11.5, yy, c2w - 13, 8.4, title, { size: 17, bold: true, color: C.navy, valign: 'middle' });
    text(c2x + 11.5, yy + 8.2, c2w - 13, hh - 8.2, body, { size: 13.5, ls: 1.0 });
  };
  step(1, y + 13.5, 'Measure', [run('The lexer and parser turn Space Invader into 60 measurements: the blue outline. It is in the collection, so it is judged by a model trained without it.')], 22);
  step(2, y + 36, 'Compare, spoke by spoke', [
    run('On every spoke, count the rings between the program and a category’s average, and square it, so a big gap costs a lot. Example, '),
    run('A', { bold: true, color: C.navy }), run(' the sound chip:'),
  ], 22);
  // bell chart for spoke 56, in spreads from the average program (the rings of the radar)
  {
    const s56 = sp(56), gx = c2x + 12, gy = y + 63, gw = c2w - 16, gh = 25, base = gy + gh, vmin = -1.8, vmax = 2.8;
    const zG = s56.zc[gi], zO = s56.zc[SI.categories.indexOf('Floppy')], zP = s56.z;
    const X = v => gx + (v - vmin) / (vmax - vmin) * gw;
    const hgt = (m, v) => (gh - 3) * Math.exp(-0.5 * (v - m) ** 2);
    const bell = (m, col, name) => {
      const pts = [];
      for (let k = 0; k <= 90; k++) { const v = vmin + (vmax - vmin) * k / 90; pts.push([X(v), base - hgt(m, v)]); }
      path([[X(vmin), base], ...pts, [X(vmax), base]], { close: true, fill: col, fillT: 72, line: col, lw: 2, name: name });
    };
    bell(zO, '8A93A3', 'other kinds bell'); bell(zG, CAT.Games.color, 'Games bell');
    seg(gx, base, gx + gw, base, { line: C.muted, lw: 1 });
    [[-1, '−1'], [0, 'average'], [1, '+1'], [2, '+2']].forEach(([v, l]) => {
      seg(X(v), base, X(v), base + 1.4, { line: C.muted, lw: 1 });
      text(X(v) - 10, base + 1.2, 20, 4.6, l, { size: 11.5, color: C.muted, align: 'center', bold: v === 0 });
    });
    seg(X(zP), gy - 3, X(zP), base, { line: BLUE, lw: 2, dash: 'dash' });
    text(X(zP) + 1.2, gy - 5, 32, 4.8, 'Space Invader', { size: 12, bold: true, color: BLUE });
    oval(X(zP), base - hgt(zG, zP), 1.5, { fill: 'B57A00', line: 'FFFFFF', lw: 0.75 });
    oval(X(zP), base - hgt(zO, zP), 1.5, { fill: '5B6475', line: 'FFFFFF', lw: 0.75 });
    text(X(zG) - 14, gy + 1.5, 28, 5, 'Games', { size: 13, bold: true, color: '9A6800', align: 'center' });
    text(X(zO) - 22, gy + 1.5, 26, 9, 'six other kinds', { size: 11.5, bold: true, color: '5B6475', align: 'center', ls: 0.9 });
  }
  text(c2x + 11.5, y + 95, c2w - 13, 11, [
    run('Penalty for Games ', {}), run(sp(56).contrib[gi].toFixed(2), { bold: true, color: '9A6800' }),
    run(', for Floppy, Graphic, Utility and three more ', {}), run(sp(56).contrib[SI.categories.indexOf('Floppy')].toFixed(2), { bold: true, color: '5B6475' }),
    run(': half the other games use the sound chip; none of their programs do.'),
  ], { size: 13.5 });
  const R0 = SI.result;
  step(3, y + 107.5, 'Add up the 60 penalties', [run('The total is the distance to each category: Games ' + R0[0].dist.toFixed(1) + ', ' + R0[1].cat + ' ' + R0[1].dist.toFixed(1)
      + ', ' + R0[2].cat + ' ' + R0[2].dist.toFixed(1) + ' … ' + R0[8].cat + ' ' + R0[8].dist.toFixed(1) + '.')], 20);
  const lead = R0[1].dist - R0[0].dist;
  step(4, y + 128, 'Turn distances into chances', [run('Closest wins. Games is ' + lead.toFixed(1) + ' closer than ' + R0[1].cat + ', so it is e^(' + lead.toFixed(1) + '/2) ≈ '
      + Math.exp(lead / 2).toFixed(0) + ' times as likely: ' + (R0[0].p * 100).toFixed(0) + '% against ' + (R0[1].p * 100).toFixed(1) + '%.')], 20);

  // --- column 3: verdict + what pushed it
  const c3x = COLX[2], c3w = CW;
  text(c3x + 2, y + 14, c3w - 4, 7, 'The verdict: chance of each category', { size: 16, bold: true, color: C.navy, valign: 'middle' });
  const vx = c3x + 33, vw = c3w - 33 - 31, rowH = 7.1, vy = y + 22;
  const pmax = R0[0].p;
  R0.forEach((r, k) => {
    const yy = vy + k * rowH;
    text(c3x + 2, yy, 30, rowH, r.cat, { size: 14, bold: k === 0, color: C.ink, align: 'right', valign: 'middle' });
    const bwid = Math.max(0.6, vw * r.p / pmax);
    rect(vx, yy + 1.1, bwid, rowH - 2.2, { fill: CAT[r.cat].color, fillT: k === 0 ? 0 : 25, name: 'prob bar ' + r.cat });
    text(vx + bwid + 1.5, yy, 28, rowH, [run((r.p * 100).toFixed(r.p < 0.1 ? 1 : 0) + '%', { bold: true, color: C.ink }), run('  ' + r.dist.toFixed(1), { color: C.faint, size: 11.5 })],
      { size: 14, valign: 'middle', wrap: false });
  });
  text(vx, vy + 9 * rowH, vw + 25, 5, 'grey number = distance (smaller is closer)', { size: 11.5, italic: true, color: C.faint });

  // what pushed it: the other eight categories' average penalty minus the Games penalty
  const pick = SI.adv.slice(0, 4).concat(SI.adv.slice(-3).reverse());
  const names = { 56: 'Sound chip', 47: 'Video chip', 57: 'Timer chip (CIA)', 36: 'Longest text', 34: 'Text length', 40: 'Statements per line',
                  12: 'Jump targets', 14: 'Addition  +', 11: 'IF decisions' };
  const ty = vy + 9 * rowH + 6.5;
  text(c3x + 2, ty, c3w - 4, 7, 'What pushed it towards Games', { size: 16, bold: true, color: C.navy, valign: 'middle' });
  const scale = 36, zx = c3x + 64 + 0.6 * scale, rh = 5.6, ry = ty + 13;
  text(zx - 62, ry - 5.6, 60, 5.2, '← away', { size: 12, color: C.bad, bold: true, valign: 'middle', align: 'right' });
  text(zx + 2, ry - 5.6, 70, 5.2, 'towards Games →', { size: 12, color: C.good, bold: true, valign: 'middle' });
  pick.forEach((p, k) => {
    const yy = ry + k * rh;
    text(c3x + 2, yy, 60, rh, [run(names[p.i] || ('Spoke ' + p.i), { color: C.ink }), run('  ' + p.i, { color: C.bar, bold: true, size: 11.5 })],
      { size: 13, align: 'right', valign: 'middle', wrap: false });
    const len = Math.abs(p.a) * scale;
    rect(p.a > 0 ? zx : zx - len, yy + 0.9, len, rh - 1.8, { fill: p.a > 0 ? C.good : C.bad, name: 'tip bar ' + p.i });
  });
  seg(zx, ry - 0.5, zx, ry + pick.length * rh + 0.5, { line: C.muted, lw: 1 });
}

// ---------------------------------------------------------------- findings (row 8)
const FIND = { y: 672, h: 93 };
{
  const x = M, w = 2 * CW + G, y = FIND.y, h = FIND.h;
  card(x, y, w, h, '6 · Not every measurement helped', { sub: 'effect size η² [11]' });
  text(x + 5, y + 13.5, w - 10, 10, [
    run('How strongly each group of measurements tells the nine kinds apart ', {}),
    run('(the share of the variation that is explained by the category, η²).', { color: C.muted }),
    run(' A measurement of pure noise would still score about 6%.', { bold: true }),
  ], { size: 14.5, ls: 1.0 });
  const fam = D.families;
  const lx = x + 4, lw = 98, bx0 = x + 106, bw = 140, vmax = 0.40, top = y + 25.5, rh = (h - 25.5 - 8) / fam.length;
  const XV = v => bx0 + bw * v / vmax;
  const famOf = {}; D.spokes.forEach(s => { (famOf[s.family] = famOf[s.family] || []).push(s); });
  fam.forEach((f, k) => {
    const yy = top + k * rh, isL = /Layout/.test(f.name);
    if (isL) rect(x + 2, yy, bx0 + bw + 27 - x - 2, rh, { fill: C.orangeTint, name: 'layout row' });
    text(lx, yy, lw, rh, f.name, { size: 14, bold: isL, color: isL ? '9C3A00' : C.ink, align: 'right', valign: 'middle', wrap: false });
    rect(bx0, yy + 1.0, Math.max(0.5, XV(f.eta) - bx0), rh - 2.0, { fill: isL ? C.orange : C.bar, fillT: 15, name: 'eta bar ' + f.name });
    text(bx0 + bw + 4, yy, 24, rh, (f.eta * 100).toFixed(1) + '%', { size: 14, bold: true, color: isL ? '9C3A00' : C.ink, valign: 'middle' });
    (famOf[f.name] || []).forEach(s => oval(XV(s.eta), yy + rh / 2, 1.05, { fill: C.ink, line: 'FFFFFF', lw: 0.5 }));
  });
  const chx = XV(D.chance);
  seg(chx, top - 1, chx, top + fam.length * rh + 0.5, { line: C.red, lw: 1.5, dash: 'dash', name: 'chance line' });
  text(chx + 1, top + fam.length * rh + 0.6, 40, 5, 'chance ≈ 6%', { size: 12, bold: true, color: C.red, valign: 'middle' });
  text(bx0 + 40, top + fam.length * rh + 0.6, bw - 40, 5, 'bar = group average     ● = one measurement', { size: 12, color: C.muted, align: 'right', valign: 'middle' });

  // callout
  const ox = bx0 + bw + 30, ow = x + w - 4 - ox, oy = y + 25.5, oh = h - 29.5;
  rect(ox, oy, ow, oh, { fill: 'FFF7F0', line: C.orange, lw: 2, radius: 2.5, name: 'layout callout' });
  text(ox + 4, oy + 2, ow - 8, oh - 4, [
    run('Layout & spacing: 7.8%', { bold: true, color: '9C3A00', size: 16, breakLine: true }),
    run('the weakest group, barely above chance.', { breakLine: true }),
    run('Tabs: ', { bold: true }), run('used in 0 of 134 programs', { breakLine: true }),
    run('Indented lines: ', { bold: true }), run('only 6 of 134', { breakLine: true }),
    run('Spacing helps people read code [14, 15] but says almost nothing about what a program does.', { italic: true, breakLine: true }),
    run('Never changed at all: ', { bold: true }), run('repeated line numbers, tabs, RESTORE:RUN restart, checksum DATA loader.'),
  ], { size: 12.5, ls: 1.0, para: 2.5 });
}
{
  const x = COLX[2], w = CW, y = FIND.y, h = FIND.h;
  card(x, y, w, h, '7 · How well does it guess?', { hsize: 24 });
  const stat = (yy, big, col, body) => {
    text(x + 3, yy, 44, 15, big, { size: 40, bold: true, color: col, valign: 'middle' });
    text(x + 48, yy, w - 51, 15, body, { size: 14.5, valign: 'middle', ls: 1.0 });
  };
  stat(y + 14, '43%', C.navy, [run('right first time', { bold: true }), run(' on the 134 collection programs, each guessed with itself left out. Random guessing: 11%; nearest neighbours [16]: 34%.')]);
  stat(y + 30, '63%', C.navy, [run('right answer in its top three', { bold: true }), run(' guesses.')]);
  stat(y + 46, '29%', C.muted, [run('right first time', { bold: true }), run(' on 38 programs from other sources (COMPUTE!, Ahoy!, …).')]);
  text(x + 3, y + 62, w - 6, 15, [
    run('Good at ', { bold: true, color: C.good }), run('Utility 17/26, Games 15/23, Application 14/18. '),
    run('Weak at ', { bold: true, color: C.bad }), run('Hardware, Printer and Music: too few examples to learn from.'),
  ], { size: 14.5, ls: 1.0 });
}

// ---------------------------------------------------------------- references (bottom band)
const REF = { y: 771, h: 58 };
{
  const x = M, w = W - 2 * M, y = REF.y, h = REF.h;
  rect(x, y, w, h, { fill: C.card, line: C.cardLine, lw: 0.75, name: 'card references' });
  rect(x, y, w, 9, { fill: C.bar, name: 'header references' });
  text(x + 4, y, w - 8, 9, [run('References', { bold: true }), run('   IEEE publications: [2], [3], [5], [7], [9], [10], [12], [14], [16]', { size: 14, color: 'DCE6F7' })],
    { size: 20, color: 'FFFFFF', valign: 'middle', wrap: false });
  const R = [
    ['S. Ugurel, R. Krovetz, C. L. Giles, “What’s the code? Automatic classification of source code archives,” ', 'Proc. ACM SIGKDD (KDD ’02)', ', pp. 632–638, 2002.', '10.1145/775047.775141'],
    ['K. Tian, M. Revelle, D. Poshyvanyk, “Using latent Dirichlet allocation for automatic categorization of software,” ', 'Proc. 6th IEEE Working Conf. Mining Software Repositories (MSR)', ', pp. 163–166, 2009.', '10.1109/MSR.2009.5069496'],
    ['C. McMillan, M. Linares-Vásquez, D. Poshyvanyk, M. Grechanik, “Categorizing software applications for maintenance,” ', 'Proc. 27th IEEE Int. Conf. Software Maintenance (ICSM)', ', pp. 343–352, 2011.', '10.1109/ICSM.2011.6080801'],
    ['M. Linares-Vásquez, C. McMillan, D. Poshyvanyk, M. Grechanik, “On using machine learning to automatically classify software applications into domain categories,” ', 'Empirical Software Engineering', ', 19(3), pp. 582–618, 2014.', '10.1007/s10664-012-9230-z'],
    ['F. Ullah, J. Wang, S. Jabbar, F. Al-Turjman, M. Alazab, “Source code authorship attribution using hybrid approach of program dependence graph and deep learning model,” ', 'IEEE Access', ', 7, pp. 141987–141999, 2019.', '10.1109/ACCESS.2019.2943639'],
    ['“64’er – Das Magazin für Computer-Fans,” online edition of the 1984–86 issues, ', '', '', null, [['64er-magazin.de', 'https://www.64er-magazin.de/'], ['; sources: ', null], ['github.com/mist64/64er-magazin.de', 'https://github.com/mist64/64er-magazin.de']]],
    ['P. Saarikoski, J. Suominen, “Computer hobbyists and the gaming industry in Finland,” ', 'IEEE Annals of the History of Computing', ', 31(3), pp. 20–33, 2009.', '10.1109/MAHC.2009.39'],
    ['G. Knoepfle, “Space Invader,” ', '64’er', ', issue 7/84. ', null, [['64er-magazin.de/8407/space_invaders.html', 'https://www.64er-magazin.de/8407/space_invaders.html']]],
    ['T. J. McCabe, “A complexity measure,” ', 'IEEE Trans. Software Engineering', ', SE-2(4), pp. 308–320, 1976.', '10.1109/TSE.1976.233837'],
    ['G. M. Draper, Y. Livnat, R. F. Riesenfeld, “A survey of radial methods for information visualization,” ', 'IEEE Trans. Visualization and Computer Graphics', ', 15(5), pp. 759–776, 2009.', '10.1109/TVCG.2009.23'],
    ['J. T. E. Richardson, “Eta squared and partial eta squared as measures of effect size in educational research,” ', 'Educational Research Review', ', 6(2), pp. 135–147, 2011.', '10.1016/j.edurev.2010.12.001'],
    ['H. Peng, F. Long, C. Ding, “Feature selection based on mutual information: criteria of max-dependency, max-relevance, and min-redundancy,” ', 'IEEE Trans. Pattern Analysis and Machine Intelligence', ', 27(8), pp. 1226–1238, 2005.', '10.1109/TPAMI.2005.159'],
    ['R. Tibshirani, T. Hastie, B. Narasimhan, G. Chu, “Diagnosis of multiple cancer types by shrunken centroids of gene expression,” ', 'PNAS', ', 99(10), pp. 6567–6572, 2002.', '10.1073/pnas.082099299'],
    ['R. P. L. Buse, W. R. Weimer, “Learning a metric for code readability,” ', 'IEEE Trans. Software Engineering', ', 36(4), pp. 546–558, 2010.', '10.1109/TSE.2009.70'],
    ['R. J. Miara, J. A. Musselman, J. A. Navarro, B. Shneiderman, “Program indentation and comprehensibility,” ', 'Communications of the ACM', ', 26(11), pp. 861–867, 1983.', '10.1145/182.358437'],
    ['T. M. Cover, P. E. Hart, “Nearest neighbor pattern classification,” ', 'IEEE Trans. Information Theory', ', 13(1), pp. 21–27, 1967.', '10.1109/TIT.1967.1053964'],
  ];
  const cols = [[0, 5], [5, 11], [11, 16]], cw = (w - 8 - 2 * 6) / 3;
  cols.forEach(([a0, a1], c) => {
    const runs = [];
    for (let k = a0; k < a1; k++) {
      const [authorsTitle, venue, rest, doi, links] = R[k];
      runs.push(run('[' + (k + 1) + '] ', { bold: true, color: C.navy }));
      runs.push(run(authorsTitle, {}));
      if (venue) runs.push(run(venue, { italic: true }));
      if (rest) runs.push(run(rest + (doi ? ' ' : ''), {}));
      const parts = doi ? [['doi.org/' + doi, 'https://doi.org/' + doi]] : links;
      parts.forEach(([t, u], j) => runs.push(run(t, u ? { color: '1F5FBF', hyperlink: { url: u } } : {})));
      runs[runs.length - 1].options.breakLine = true;
    }
    text(x + 4 + c * (cw + 6), y + 10.6, cw, h - 11.6, runs, { size: 9, color: C.text, ls: 0.96, para: 1.2, name: 'references column ' + (c + 1) });
  });
}

pres.writeFile({ fileName: OUT }).then(f => console.log('wrote', f));
