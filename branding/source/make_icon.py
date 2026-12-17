"""Draws the Arc Translocators icon (two linked plates under a beam) and writes every size into branding/icon."""
from pathlib import Path
from PIL import Image, ImageDraw

out = Path(__file__).resolve().parents[1] / "icon"; out.mkdir(parents=True, exist_ok=True)
FILL, TOP, EDGE = (24, 22, 38), (58, 54, 88), (46, 42, 70)
OB, OBH, OBD = (42, 36, 54), (78, 64, 98), (22, 18, 30)
V, VH, VD = (184, 80, 228), (242, 196, 255), (120, 46, 176)
C, CH, CD = (40, 200, 255), (216, 246, 255), (11, 79, 208)
CU, CUH, CUD = (206, 114, 78), (234, 156, 108), (140, 68, 46)
Y, YH = (255, 216, 74), (255, 244, 180)


def frame():
    im = Image.new("RGBA", (32, 32)); d = ImageDraw.Draw(im)
    d.rectangle([2, 0, 29, 31], fill=EDGE); d.rectangle([0, 2, 31, 29], fill=EDGE); d.rectangle([1, 1, 30, 30], fill=EDGE)
    d.rectangle([2, 0, 29, 0], fill=TOP)
    d.rectangle([2, 2, 29, 29], fill=FILL)
    for i in range(6, 30, 6):
        d.line([i, 2, i, 29], fill=(28, 26, 45)); d.line([2, i, 29, i], fill=(28, 26, 45))
    return im, d


def plate(d, x, y, s, frame_c, face, mark, hi, ring=False):
    d.rectangle([x + 1, y + 1, x + s, y + s], fill=(10, 9, 16))
    d.rectangle([x, y, x + s - 1, y + s - 1], fill=frame_c)
    d.rectangle([x + 2, y + 2, x + s - 3, y + s - 3], fill=face)
    d.rectangle([x + 3, y + 3, x + s - 4, y + s - 4], fill=mark)
    if ring:
        d.rectangle([x + 4, y + 4, x + s - 5, y + s - 5], fill=face)
    else:
        d.rectangle([x + 4, y + 4, x + s - 5, y + s - 5], fill=hi)


def bezier(p0, p1, p2, p3, n=90):
    for i in range(n + 1):
        t = i / n; s = 1 - t
        yield tuple(round(s**3 * a + 3 * s * s * t * b + 3 * s * t * t * c + t**3 * e) for a, b, c, e in zip(p0, p1, p2, p3))


def beam(d, pts, body, core, deep):
    pts = list(pts)
    for x, y in pts:
        d.rectangle([x - 1, y - 1, x + 1, y + 1], fill=deep)
    for x, y in pts:
        d.rectangle([x, y - 1, x, y], fill=body)
    for x, y in pts:
        d.point((x, y), fill=core)


def cube(d, x, y):
    d.rectangle([x - 2, y - 2, x + 2, y + 2], fill=(20, 90, 100))
    d.rectangle([x - 1, y - 1, x + 1, y + 1], fill=(92, 230, 222))
    d.point((x - 1, y - 1), fill=(230, 255, 252))


def option_a():
    im, d = frame()
    beam(d, bezier((8, 20), (6, 1), (26, 1), (24, 20)), V, VH, VD)
    plate(d, 3, 18, 11, OBH, OBD, V, VH)
    plate(d, 18, 18, 11, OBH, OBD, V, VH, ring=True)
    cube(d, 16, 6)
    return im


im = option_a()
for size in (32, 64, 128, 256, 512, 1024):
    im.resize((size, size), Image.NEAREST).save(out / f"icon_{size}.png")
im.resize((512, 512), Image.NEAREST).save(out / "arctranslocators_logo.png")
rects = [f'<rect x="{x}" y="{y}" width="1" height="1" fill="#%02x%02x%02x"/>' % im.getpixel((x, y))[:3]
         for y in range(32) for x in range(32) if im.getpixel((x, y))[3]]
(out / "icon.svg").write_text('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 32 32" shape-rendering="crispEdges">'
                              + "".join(rects) + "</svg>\n", encoding="utf-8", newline="\n")
print("wrote icons to", out)
