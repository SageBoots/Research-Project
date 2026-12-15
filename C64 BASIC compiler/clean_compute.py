"""Remove COMPUTE! Automatic Proofreader checksums from saved listings.

Proofreader v1 (1983-86) printed a checksum as ':rem 123' at the end of each line; v2 (1986-) printed a
two-letter prefix like 'CB 10 PRINT'. Neither is program code written by the author, so both are removed.
A file is treated as checksummed only when at least 90% of its lines carry the marker. Whitespace that
only aligned the checksum column is removed with it.

The archive pages also keep the indent of the magazine's narrow printed columns where a long BASIC line
was wrapped, e.g. 'PRI     NT' or 'HOUSEPAI     NTER'. COMPUTE! never prints real runs of spaces (it writes
{5 SPACES}, and {SPACE} for a space at a wrap point), so in COMPUTE! files every run of 3 or more spaces is
such an indent and is removed. Nothing else is changed.
"""
import glob, os, re, sys, json
SRC, DST = sys.argv[1], sys.argv[2]
COMPUTE = set(open(sys.argv[3]).read().split('\n')) if len(sys.argv) > 3 else set()
WRAP = re.compile(r' {3,}')
REM = re.compile(r'[ \t]*:?[ \t]*[;r]em[ \t]*[0-9lI]{1,3}[ \t]*$', re.I)
PRE = re.compile(r'^[A-Z]{2} (?=\d)')
log = {}
for p in sorted(glob.glob(os.path.join(SRC, '*', '*.txt'))):
    rel = os.path.relpath(p, SRC)
    text = open(p, encoding='utf-8').read()
    lines = text.split('\n')
    if lines and lines[-1] == '':
        lines = lines[:-1]
    n = len(lines)
    rem = sum(bool(REM.search(l)) for l in lines)
    pre = sum(bool(PRE.match(l)) for l in lines)
    style = 'rem' if rem >= 0.9 * n else 'prefix' if pre >= 0.9 * n else 'none'
    out, changed, wraps = [], 0, 0
    for l in lines:
        m = l
        if style == 'rem':
            m = REM.sub('', l)
        elif style == 'prefix':
            m = PRE.sub('', l)
        if rel in COMPUTE:
            w = WRAP.sub('', m)
            wraps += w != m
            m = w
        changed += m != l
        out.append(m)
    os.makedirs(os.path.join(DST, os.path.dirname(rel)), exist_ok=True)
    open(os.path.join(DST, rel), 'w', encoding='utf-8').write('\n'.join(out) + '\n')
    log[rel] = {'style': style, 'lines': n, 'changed': changed, 'wrap_joins': wraps}
json.dump(log, open(os.path.join(DST, 'checksum_cleaning.json'), 'w'), indent=1)
for k, v in log.items():
    print(f"{v['style']:6} {v['changed']:4}/{v['lines']:<4} wraps={v['wrap_joins']:3} {k}")
