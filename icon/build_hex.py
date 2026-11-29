# -*- coding: utf-8 -*-
"""Hexagon-geometry Minecraft x SCP mod icon (all lines on a 30/60 deg hex grid)."""
import os, math

OUT = os.path.dirname(os.path.abspath(__file__))


def fnum(v):
    return ("%.3f" % v).rstrip("0").rstrip(".")


def P(cx, cy, r, deg):
    a = math.radians(deg)
    return (cx + r * math.cos(a), cy - r * math.sin(a))


def poly(pts):
    return " ".join("%s,%s" % (fnum(x), fnum(y)) for x, y in pts)


def hex_vertices(cx, cy, R, start=90):
    return [P(cx, cy, R, start + 60 * k) for k in range(6)]


def lerp(a, b, t):
    return (a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t)


def cubic_arrow(cx, cy, deg, r_tip, head_len, head_hw, tail_r, shaft_hw):
    """Classic SCP-style inward arrow, oriented along hex-grid radial."""
    u = (math.cos(math.radians(deg)), -math.sin(math.radians(deg)))       # outward
    tg = (math.cos(math.radians(deg + 90)), -math.sin(math.radians(deg + 90)))  # tangent
    tip = (cx + u[0] * r_tip, cy + u[1] * r_tip)
    bc = (cx + u[0] * (r_tip + head_len), cy + u[1] * (r_tip + head_len))
    tail = (cx + u[0] * tail_r, cy + u[1] * tail_r)

    hbL = (bc[0] + tg[0] * head_hw, bc[1] + tg[1] * head_hw)
    hbR = (bc[0] - tg[0] * head_hw, bc[1] - tg[1] * head_hw)
    sTL = (tail[0] + tg[0] * shaft_hw, tail[1] + tg[1] * shaft_hw)
    sTR = (tail[0] - tg[0] * shaft_hw, tail[1] - tg[1] * shaft_hw)
    return [tip, hbL, sTL, sTR, hbR]


def iso_cube(cx, cy, a, inset=0.6):
    """True isometric cube (edges at 30/90/150 deg). a = half horizontal width."""
    b = a * math.tan(math.radians(30))
    S = a / math.cos(math.radians(30))
    H = S
    cy1 = cy - (H) / 2.0
    A = (cx, cy1 - b); B = (cx + a, cy1); C = (cx, cy1 + b); D = (cx - a, cy1)
    B2 = (B[0], B[1] + H); C2 = (C[0], C[1] + H); D2 = (D[0], D[1] + H)
    # top-face inset rhombus
    di = [(cx + (p[0] - cx) * inset, cy1 + (p[1] - cy1) * inset) for p in (A, B, C, D)]
    return dict(A=A, B=B, C=C, D=D, B2=B2, C2=C2, D2=D2, di=di)


def build(dark=False, motto=False, tabs=True, k=0.94, dy=0.0, mode="pierce"):
    bg = "#0b0b0b" if dark else "#ffffff"
    ink = "#f4f2ec" if dark else "#0d0d0d"
    face = bg

    out = ['<?xml version="1.0" encoding="UTF-8"?>',
           '<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024" viewBox="0 0 100 100" role="img" aria-label="Minecraft SCP mod icon (hex geometry)">',
           '<rect x="0" y="0" width="100" height="100" fill="%s"/>' % bg,
           '<g transform="translate(50 50) scale(%s) translate(-50 -50) translate(0 %s)">' % (fnum(k), fnum(dy))]

    # ---- outer hexagon frame (band) ----
    cx = cy = 50.0
    Rf = 43.5
    bw = 6.2
    verts = hex_vertices(cx, cy, Rf)
    out.append('<polygon points="%s" fill="none" stroke="%s" stroke-width="%s" stroke-linejoin="miter"/>'
               % (poly(verts), ink, fnum(bw)))
    if tabs:
        tab_half = 3.6
        tab_h = tab_half * math.sqrt(3)
        for deg in (90, 210, 330):
            V = P(cx, cy, Rf, deg)
            u = (math.cos(math.radians(deg)), -math.sin(math.radians(deg)))
            tg = (math.cos(math.radians(deg + 90)), -math.sin(math.radians(deg + 90)))
            b1 = (V[0] + tg[0] * tab_half, V[1] + tg[1] * tab_half)
            b2 = (V[0] - tg[0] * tab_half, V[1] - tg[1] * tab_half)
            ap = (V[0] + u[0] * tab_h, V[1] + u[1] * tab_h)
            out.append('<polygon points="%s" fill="%s"/>' % (poly([b1, b2, ap]), ink))

    # ---- inner hexagon ring ----
    Rr = 25.5
    rw = 4.6
    hv = hex_vertices(cx, cy, Rr)      # index 0 at 90deg, then 150,210,270,330,30
    if mode in ("inside", "cross"):
        # continuous regular-hexagon ring
        out.append('<polygon points="%s" fill="none" stroke="%s" stroke-width="%s" stroke-linejoin="miter"/>'
                   % (poly(hv), ink, fnum(rw)))
    else:
        # broken hexagon ring: 3 gaps at alternate vertices 90(0),210(2),330(4)
        g = 6.6  # gap half-length along edge at each gap vertex
        for (iA, iB) in [(0, 2), (2, 4), (4, 0)]:
            iM = (iA + 1) % 6
            A = hv[iA]; M = hv[iM]; Bv = hv[iB]
            S = lerp(A, M, g / Rr)
            E = lerp(M, Bv, 1 - g / Rr)
            out.append('<polyline points="%s" fill="none" stroke="%s" stroke-width="%s" stroke-linejoin="miter" stroke-linecap="butt"/>'
                       % (poly([S, M, E]), ink, fnum(rw)))

    # ---- three inward arrows ----
    for deg in (90, 210, 330):
        if mode == "inside":
            pts = cubic_arrow(cx, cy, deg, r_tip=10.6, head_len=4.8,
                              head_hw=3.7, tail_r=21.2, shaft_hw=1.5)
        else:
            pts = cubic_arrow(cx, cy, deg, r_tip=10.6, head_len=6.2,
                              head_hw=5.0, tail_r=29.0, shaft_hw=2.3)
        out.append('<polygon points="%s" fill="%s"/>' % (poly(pts), ink))

    # ---- central isometric Minecraft block ----
    cube = iso_cube(cx, cy, a=8.3, inset=0.62)
    out.append('<g stroke="%s" stroke-width="1.5" stroke-linejoin="round" stroke-linecap="round">' % ink)
    out.append('<polygon points="%s" fill="%s"/>' % (poly([cube['D'], cube['C'], cube['C2'], cube['D2']]), face))
    out.append('<polygon points="%s" fill="%s"/>' % (poly([cube['B'], cube['C'], cube['C2'], cube['B2']]), face))
    out.append('<polygon points="%s" fill="%s"/>' % (poly([cube['A'], cube['B'], cube['C'], cube['D']]), face))
    out.append('</g>')
    # top-face inset rhombus (a hexagon component: 2 equilateral triangles)
    out.append('<polygon points="%s" fill="none" stroke="%s" stroke-width="1.0"/>'
               % (poly(cube['di']), ink))
    # two tiny triangles on the top face as "pixel" flecks (equilateral)
    def small_tri(cx0, cy0, s, rot):
        a = math.radians(rot)
        return [(cx0 + s * math.cos(a + math.radians(90 * t)), cy0 - s * math.sin(a + math.radians(90 * t))) for t in (0, 1, 2)]
    # skip flecks for cleanliness

    out.append('</g>')
    if motto:
        out.append('<text x="50" y="91.6" text-anchor="middle" font-family="Arial, Helvetica, sans-serif" '
                   'font-size="4.6" font-weight="700" letter-spacing="0.85" fill="%s">SECURE&#160;CONTAIN&#160;PROTECT</text>' % ink)
    out.append('</svg>')
    return "\n".join(out)


variants = {
    "hex_light.svg": build(False, False, True, mode="pierce"),
    "hex_dark.svg": build(True, False, True, mode="pierce"),
    "hexc_light.svg": build(False, False, True, mode="cross"),
    "hexc_dark.svg": build(True, False, True, mode="cross"),
    "hexin_light.svg": build(False, False, True, mode="inside"),
    "hexin_dark.svg": build(True, False, True, mode="inside"),
}
for name, svg in variants.items():
    open(os.path.join(OUT, name), "w", encoding="utf-8").write(svg)
    print("wrote", name)
