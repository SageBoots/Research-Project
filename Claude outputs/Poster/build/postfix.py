"""Swap the slide background for the template's vertical gradient (Poster_Template3)."""
import re, sys, zipfile, shutil
src, dst = sys.argv[1], sys.argv[2]
GRAD = ('<p:bg><p:bgPr><a:gradFill><a:gsLst><a:gs pos="0"><a:srgbClr val="F5F7FC"/></a:gs>'
        '<a:gs pos="74000"><a:srgbClr val="D0CECE"/></a:gs><a:gs pos="83000"><a:srgbClr val="D0CECE"/></a:gs>'
        '<a:gs pos="100000"><a:srgbClr val="C5D3ED"/></a:gs></a:gsLst><a:lin ang="5400000" scaled="0"/></a:gradFill>'
        '<a:effectLst/></p:bgPr></p:bg>')
zin = zipfile.ZipFile(src)
zout = zipfile.ZipFile(dst + '.tmp', 'w', zipfile.ZIP_DEFLATED)
for it in zin.infolist():
    data = zin.read(it.filename)
    if it.filename == 'ppt/slides/slide1.xml':
        s = data.decode('utf8')
        s, n = re.subn(r'<p:bg>.*?</p:bg>', GRAD, s, count=1, flags=re.S)
        assert n == 1, 'no background found'
        # round line joins so sharp radar spikes do not overshoot the rim
        def rj(m):
            body = m.group(0)
            if '<a:solidFill>' not in body or '<a:round/>' in body:
                return body
            k = body.find('<a:headEnd')
            if k < 0: k = body.find('<a:tailEnd')
            if k < 0: k = body.rfind('</a:ln>')
            return body[:k] + '<a:round/>' + body[k:]
        s = re.sub(r'<a:ln\b[^>]*>.*?</a:ln>', rj, s, flags=re.S)
        s = s.replace('<a:ln></a:ln>', '<a:ln><a:noFill/></a:ln>')
        data = s.encode('utf8')
    zout.writestr(it, data)
zout.close(); shutil.move(dst + '.tmp', dst)
print('background replaced')
