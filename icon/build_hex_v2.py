# -*- coding: utf-8 -*-
"""
Minecraft x SCP Mod Icon (SVG, 1:1, symmetric, black & white).
All contours are strictly constructed from regular hexagons and their
constituent parts (equilateral triangles, 60/120-deg rhombuses, trapezoids).
"""
import os
import math

OUT = os.path.dirname(os.path.abspath(__file__))


def f(v):
    return ("%.3f" % v).rstrip("0").rstrip(".")


def pt(cx, cy, r, deg):
    a = math.radians(deg)
    return (cx + r * math.cos(a), cy - r * math.sin(a))


def pts_str(pts):
    return " ".join("%s,%s" % (f(x), f(y)) for x, y in pts)


def hex_verts(cx, cy, r, start=90):
    return [pt(cx, cy, r, start + 60 * k) for k in range(6)]


def lerp(a, b, t):
    return (a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t)


def build_svg(dark=False):
    bg = "#0d0d0d" if dark else "#ffffff"
    ink = "#f5f5f5" if dark else "#111111"
    face = bg

    cx, cy = 50.0, 50.0

    lines = [
        '<?xml version="1.0" encoding="UTF-8"?>',
        '<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024" viewBox="0 0 100 100" role="img" aria-label="Minecraft SCP Mod Icon">',
        f'  <rect width="100" height="100" fill="{bg}"/>',
    ]

    # 1. Outer regular hexagon frame
    r_outer = 40.0
    w_outer = 4.8
    outer_v = hex_verts(cx, cy, r_outer, 90)
    lines.append(
        f'  <polygon points="{pts_str(outer_v)}" fill="none" stroke="{ink}" '
        f'stroke-width="{f(w_outer)}" stroke-linejoin="miter"/>'
    )

    # 2. Three symmetric flat-topped trapezoid lugs at 90, 210, 330 deg
    #    (each lug is a 60-deg isosceles trapezoid = half of a regular hexagon)
    for deg in (90, 210, 330):
        u = (math.cos(math.radians(deg)), -math.sin(math.radians(deg)))
        t = (math.cos(math.radians(deg + 90)), -math.sin(math.radians(deg + 90)))
        base_r = r_outer + w_outer * 0.35
        lug_h = 5.2
        half_w_base = 8.4
        half_w_top = half_w_base - lug_h / math.sqrt(3)
        b1 = (cx + u[0] * base_r + t[0] * half_w_base, cy + u[1] * base_r + t[1] * half_w_base)
        b2 = (cx + u[0] * base_r - t[0] * half_w_base, cy + u[1] * base_r - t[1] * half_w_base)
        t2 = (cx + u[0] * (base_r + lug_h) - t[0] * half_w_top, cy + u[1] * (base_r + lug_h) - t[1] * half_w_top)
        t1 = (cx + u[0] * (base_r + lug_h) + t[0] * half_w_top, cy + u[1] * (base_r + lug_h) + t[1] * half_w_top)
        lines.append(f'  <polygon points="{pts_str([b1, b2, t2, t1])}" fill="{ink}"/>')

    # 3. Inner broken regular hexagon ring (3-fold symmetric gaps at 90, 210, 330 deg)
    r_inner = 26.5
    w_inner = 4.2
    hv = hex_verts(cx, cy, r_inner, 90)
    gap_frac = 0.24
    for iA, iB in [(0, 2), (2, 4), (4, 0)]:
        iM = (iA + 1) % 6
        A, M, B = hv[iA], hv[iM], hv[iB]
        S = lerp(A, M, gap_frac)
        E = lerp(M, B, 1.0 - gap_frac)
        lines.append(
            f'  <polyline points="{pts_str([S, M, E])}" fill="none" stroke="{ink}" '
            f'stroke-width="{f(w_inner)}" stroke-linejoin="miter" stroke-linecap="butt"/>'
        )

    # 4. Three inward arrows at 90, 210, 330 deg (exact 60-deg equilateral triangle heads)
    r_tip = 13.8
    head_len = 5.4
    head_hw = head_len / math.sqrt(3)  # exact 60-deg equilateral triangle
    tail_r = 29.5
    shaft_hw = 1.45
    for deg in (90, 210, 330):
        u = (math.cos(math.radians(deg)), -math.sin(math.radians(deg)))
        t = (math.cos(math.radians(deg + 90)), -math.sin(math.radians(deg + 90)))
        tip = (cx + u[0] * r_tip, cy + u[1] * r_tip)
        bc = (cx + u[0] * (r_tip + head_len), cy + u[1] * (r_tip + head_len))
        tail = (cx + u[0] * tail_r, cy + u[1] * tail_r)
        hbL = (bc[0] + t[0] * head_hw, bc[1] + t[1] * head_hw)
        hbR = (bc[0] - t[0] * head_hw, bc[1] - t[1] * head_hw)
        sTL = (tail[0] + t[0] * shaft_hw, tail[1] + t[1] * shaft_hw)
        sTR = (tail[0] - t[0] * shaft_hw, tail[1] - t[1] * shaft_hw)
        lines.append(f'  <polygon points="{pts_str([tip, hbL, sTL, sTR, hbR])}" fill="{ink}"/>')

    # 5. Central Minecraft Block = regular hexagon divided into 3 congruent 60/120-deg rhombuses
    r_cube = 10.2
    cv = hex_verts(cx, cy, r_cube, 90)  # 0:top, 1:top-left, 2:bot-left, 3:bot, 4:bot-right, 5:top-right
    C = (cx, cy)
    # Three faces
    top_face = [cv[0], cv[5], C, cv[1]]
    left_face = [cv[1], C, cv[3], cv[2]]
    right_face = [cv[5], cv[4], cv[3], C]

    lines.append(f'  <g stroke="{ink}" stroke-width="1.6" stroke-linejoin="round" stroke-linecap="round">')
    lines.append(f'    <polygon points="{pts_str(left_face)}" fill="{face}"/>')
    lines.append(f'    <polygon points="{pts_str(right_face)}" fill="{face}"/>')
    lines.append(f'    <polygon points="{pts_str(top_face)}" fill="{face}"/>')
    lines.append('  </g>')

    # Symmetric inner rhombus on top face (2 equilateral triangles) for crisp Minecraft block detail
    tc = ((cv[0][0] + C[0]) * 0.5, (cv[0][1] + C[1]) * 0.5)
    k_in = 0.52
    top_in = [(tc[0] + (p[0] - tc[0]) * k_in, tc[1] + (p[1] - tc[1]) * k_in) for p in top_face]
    lines.append(
        f'  <polygon points="{pts_str(top_in)}" fill="none" stroke="{ink}" '
        f'stroke-width="1.05" stroke-linejoin="round"/>'
    )

    lines.append('</svg>')
    return "\n".join(lines)


if __name__ == "__main__":
    for name, dark in [("scp_mc_light.svg", False), ("scp_mc_dark.svg", True)]:
        path = os.path.join(OUT, name)
        with open(path, "w", encoding="utf-8") as fh:
            fh.write(build_svg(dark=dark))
        print("wrote", path)
