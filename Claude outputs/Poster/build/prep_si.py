"""Space Invader data for the poster: prediction (held-out model, normalised view) and the zoomed-out listing."""
import json, re
from PIL import Image, ImageDraw
d = json.load(open('/tmp/claude-0/poster/ex/Space_Invaders.txt.json'))
cats = d['categories']; G = cats.index('Games')
S = d['spokes']
z = lambda s, v: None if v is None else (v - s['overall']) / s['scale']
spokes = []
for s in S:
    spokes.append({'i': s['i'], 'name': s['name'], 'x': s['x'], 'z': z(s, s['x']),
                   'zc': [z(s, c) for c in s['centroid']], 'contrib': s['contrib'], 'raw': s['raw']})
dist = [sum(s['contrib'][k] for s in S) for k in range(len(cats))]
result = sorted([{'cat': c, 'p': p, 'dist': dist[k], 'n': d['counts'][k]} for k, (c, p) in enumerate(zip(cats, d['prob']))],
                key=lambda r: -r['p'])
adv = []
for s in S:
    o = [s['contrib'][k] for k in range(len(cats)) if k != G]
    adv.append({'i': s['i'], 'a': sum(o) / len(o) - s['contrib'][G]})
adv.sort(key=lambda r: -r['a'])
out = {'categories': cats, 'counts': d['counts'], 'spokes': spokes, 'result': result, 'adv': adv, 'heldOut': d['heldOut'],
       'trainingPrograms': d['n']}
json.dump(out, open('/tmp/claude-0/poster/si_data.json', 'w'), indent=1)
print([(r['cat'], round(r['p'] * 100, 1), round(r['dist'], 2), r['n']) for r in result])

# ---- the zoomed-out listing: one bar per statement, code lines bright, DATA lines dim
lines = open('/home/claude/work/cc/BASIC Programs/Games/Space Invaders.txt', encoding='utf-8').read().splitlines()
lines = [l for l in lines if l.strip()]
def shown_len(t):
    return len(re.sub(r'\{[^}]*\}', '#', t))
kinds = ['data' if re.match(r'\s*\d+\s*data', l, re.I) else 'code' for l in lines]
cols, dpi = 7, 600
W_mm, H_mm, gap_mm = 124.0, 80.0, 2.2
per = -(-len(lines) // cols)
col_w = (W_mm - (cols - 1) * gap_mm) / cols
row_h = H_mm / per
px = lambda mm: int(round(mm / 25.4 * dpi))
img = Image.new('RGB', (px(W_mm), px(H_mm)), (0x40, 0x31, 0x8d))
dr = ImageDraw.Draw(img)
char_mm = col_w / 50.0
for n, (l, k) in enumerate(zip(lines, kinds)):
    c, r = divmod(n, per)
    x0 = c * (col_w + gap_mm) + 0.6
    y0 = r * row_h + row_h * 0.18
    y1 = y0 + row_h * 0.62
    colr = (0xd8, 0xd4, 0xff) if k == 'code' else (0x86, 0x7a, 0xd6)
    # line number, a gap, then the statements as bars separated by small gaps
    m = re.match(r'\s*(\d+)\s*(.*)$', l)
    num, body = m.group(1), m.group(2)
    x = x0
    dr.rectangle([px(x), px(y0), px(x + len(num) * char_mm), px(y1)], fill=(0xa8, 0xa0, 0xf0))
    x += (len(num) + 1) * char_mm
    for stmt in re.split(r':(?=(?:[^"]*"[^"]*")*[^"]*$)', body):
        w = shown_len(stmt) * char_mm
        if x >= x0 + col_w - 0.8: break
        w = min(w, x0 + col_w - 0.8 - x)
        if w > 0: dr.rectangle([px(x), px(y0), px(x + w), px(y1)], fill=colr)
        x += w + char_mm
img.save('/tmp/claude-0/poster/img/si_overview.png', optimize=True)
first_data = kinds.index('data')
meta = {'lines': len(lines), 'data_lines': kinds.count('data'), 'code_lines': kinds.count('code'), 'per_col': per, 'cols': cols,
        'col_w': col_w, 'gap': gap_mm, 'row_h': row_h, 'W': W_mm, 'H': H_mm, 'first_data_index': first_data,
        'first_line_no': lines[0].split()[0], 'last_line_no': re.match(r'\s*(\d+)', lines[-1]).group(1)}
json.dump(meta, open('/tmp/claude-0/poster/img/si_overview.json', 'w'), indent=1)
print(meta)
print('\n'.join(lines[:15]))
