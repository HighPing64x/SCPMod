# -*- coding: utf-8 -*-
"""Generate Minecraft x SCP mod icon SVGs (black & white, 1:1, vertically symmetric)."""
import os

OUT = os.path.dirname(os.path.abspath(__file__))

# --- Accurate SCP emblem geometry (Wikimedia / sigma logo, viewBox 0..100) ---
P_FRAME = ("m36.241 3.9926-0.2969 1.1113-2.1523 8.0312c-14.728 6.4386-24.32 20.966-24.32 "
"37.09 0 1.5096 0.1286 3.0139 0.2969 4.5137l-6.6856 6.6855 13.76 23.832 9.1504-2.4512"
"c6.9584 5.1257 15.351 7.9473 24.008 7.9473 8.6569 5e-5 17.051-2.8209 24.01-7.9473"
"l9.1485 2.4512 13.76-23.832-6.6855-6.6855c0.1683-1.5 0.2969-3.0039 0.2969-4.5137 "
"0-16.124-9.5925-30.651-24.32-37.09l-2.4493-9.1426zm2.3008 3h22.916l2.2188 8.2754 "
"0.6836 0.2832c14.029 5.8097 23.17 19.489 23.17 34.674 0 1.6394-0.1081 3.277-0.3223 "
"4.9023l-0.096 0.73242 6.0586 6.0586-11.459 19.844-8.2754-2.2168-0.5859 0.45117"
"c-6.5549 5.0307-14.587 7.7559-22.85 7.7559-8.2629 5e-5-16.295-2.7252-22.85-7.7559"
"l-0.586-0.45117-8.2754 2.2168-11.459-19.844 6.0586-6.0586-0.096-0.73438"
"c-0.2141-1.6252-0.3222-3.2612-0.3222-4.9004 1e-4-15.185 9.1423-28.864 23.172-34.674"
"l0.6836-0.2832z")

P_INNER = ("m47.751 19.473v3.8516c-13.836 1.1486-24.75 12.774-24.75 26.9 0 4.1111 "
"0.9267 8.0084 2.5781 11.5l-3.334 1.9258 2.25 3.8965 3.3418-1.9297c4.8829 7.008 "
"12.996 11.607 22.164 11.607 9.1676 0 17.279-4.5995 22.162-11.607l3.3437 1.9297 "
"2.25-3.8965-3.3359-1.9258c1.6515-3.4917 2.5801-7.3888 2.5801-11.5 0-14.127-10.914-25.752"
"-24.75-26.9v-3.8516zm0 8.3633v9.6367h-3.8125l6.0625 10.5 6.0625-10.5h-3.8125v-9.6367"
"c11.391 1.1244 20.25 10.695 20.25 22.389 0 3.3002-0.7115 6.428-1.9805 9.248"
"l-8.3535-4.8223 1.9062-3.3008-12.123-2e-3 6.0625 10.5 1.9043-3.3008 8.3535 4.8223"
"c-4.08 5.6688-10.731 9.3555-18.27 9.3555-7.5388 0-14.19-3.6867-18.27-9.3555"
"l8.3536-4.8223 1.9043 3.3008 6.0625-10.5h-12.123l1.9063 3.3027-8.3536 4.8223"
"c-1.269-2.82-1.9804-5.9478-1.9804-9.248 0-11.693 8.859-21.264 20.25-22.389z")


def fnum(v):
    return ("%.3f" % v).rstrip("0").rstrip(".")


def cube_group(cx, cy, W, H, ink, face, style="speckle"):
    """Isometric Minecraft grass block, vertically centered, symmetric texture."""
    T = (W + H) / 2.0
    A = (cx, cy - T); B = (cx + W, cy - T + W * 0.5)
    C = (cx, cy - T + W); D = (cx - W, cy - T + W * 0.5)
    B2 = (B[0], B[1] + H); C2 = (C[0], C[1] + H); D2 = (D[0], D[1] + H)

    def pts(*ps):
        return " ".join("%s,%s" % (fnum(p[0]), fnum(p[1])) for p in ps)

    sw = max(0.8, W * 0.065)
    s = ['<g stroke="%s" stroke-width="%s" stroke-linejoin="round" stroke-linecap="round">'
         % (ink, fnum(sw))]
    s.append('<polygon points="%s" fill="%s"/>' % (pts(D, C, C2, D2), face))
    s.append('<polygon points="%s" fill="%s"/>' % (pts(B, C, C2, B2), face))
    s.append('<polygon points="%s" fill="%s"/>' % (pts(A, B, C, D), face))
    s.append('</g>')

    m = []
    def sq(x, y, w, h, f):
        return '<rect x="%s" y="%s" width="%s" height="%s" fill="%s"/>' % (
            fnum(x), fnum(y), fnum(w), fnum(h), f)

    t = W * 0.085
    tcx = cx; tcy = A[1] + W * 0.5
    if style == "speckle":
        # symmetric grass speckle on the top face
        top = [(0.0, -0.60), (0.0, 0.02), (0.0, 0.60), (0.20, -0.32), (0.40, 0.10),
               (0.18, 0.42), (0.52, -0.02), (0.32, 0.55), (0.62, -0.36), (0.10, -0.04)]
        for u, v in top:
            for uu in ([u] if abs(u) < 1e-9 else [u, -u]):
                m.append(sq(tcx + uu * W - t / 2, tcy + v * W * 0.5 - t / 2, t, t, ink))
        # symmetric dirt speckle on both side faces
        lvx, lvy = (C[0] - D[0]), (C[1] - D[1])
        rvx, rvy = (C[0] - B[0]), (C[1] - B[1])
        sides = [(0.15, 0.15), (0.40, 0.40), (0.66, 0.60), (0.24, 0.72),
                 (0.56, 0.20), (0.84, 0.46), (0.10, 0.50), (0.48, 0.84)]
        for a, b in sides:
            m.append(sq(D[0] + a * lvx - t / 2, D[1] + a * lvy + b * H - t / 2, t, t, ink))
            m.append(sq(B[0] + a * rvx - t / 2, B[1] + a * rvy + b * H - t / 2, t, t, ink))
    elif style == "bevel":
        c0y = A[1] + W * 0.5
        k = 0.60
        def ip(p):
            return (cx + (p[0] - cx) * k, c0y + (p[1] - c0y) * k)
        m.append('<polygon points="%s" fill="none" stroke="%s" stroke-width="%s"/>'
                 % (pts(ip(A), ip(B), ip(C), ip(D)), ink, fnum(sw * 0.55)))
    return "\n".join(s) + "\n" + "\n".join(m)


def make_svg(dark=False, motto=False, k=0.92, dy=0.0, cube_w=9.5, cube_h=8.5,
             cube_dy=0.4, style="speckle"):
    bg = "#0b0b0b" if dark else "#ffffff"
    ink = "#f4f2ec" if dark else "#0d0d0d"
    face = bg

    p = ['<?xml version="1.0" encoding="UTF-8"?>',
         '<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024" viewBox="0 0 100 100" role="img" aria-label="Minecraft SCP mod icon">',
         '<rect x="0" y="0" width="100" height="100" fill="%s"/>' % bg,
         '<g transform="translate(50 50) scale(%s) translate(-50 -50) translate(0 %s)">' % (fnum(k), fnum(dy)),
         '<path d="%s" fill="%s" fill-rule="evenodd"/>' % (P_FRAME, ink),
         '<path d="%s" fill="%s"/>' % (P_INNER, ink),
         cube_group(50, 50 + cube_dy, cube_w, cube_h, ink, face, style),
         '</g>']
    if motto:
        p.append('<text x="50" y="91.6" text-anchor="middle" font-family="Arial, Helvetica, sans-serif" '
                 'font-size="4.6" font-weight="700" letter-spacing="0.85" fill="%s">SECURE&#160;CONTAIN&#160;PROTECT</text>' % ink)
    p.append('</svg>')
    return "\n".join(p)


variants = {}
for dark in (False, True):
    sfx = "_dark" if dark else "_light"
    variants["icon%s.svg" % sfx] = make_svg(dark=dark, motto=False)
    variants["icon%s_motto.svg" % sfx] = make_svg(dark=dark, motto=True, k=0.67, dy=-5.0,
                                                  cube_w=7.1, cube_h=6.3, cube_dy=0.3)
    variants["icon%s_bevel.svg" % sfx] = make_svg(dark=dark, motto=False, style="bevel")

for name, svg in variants.items():
    with open(os.path.join(OUT, name), "w", encoding="utf-8") as f:
        f.write(svg)
    print("wrote", name)
