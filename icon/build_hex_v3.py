# -*- coding: utf-8 -*-
"""
Minecraft x SCP Mod Icon - Strictly following the user's sketch geometry.
All contours are constructed from regular hexagons (30/90/150 deg edges).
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


def outer_clover_hex(cx, cy, R_main, r_ear, ear_offset):
    """
    Construct the exact outer silhouette from the user's sketch:
    A main regular hexagon (vertices at 90, 150, 210, 270, 330, 30 deg)
    merged with 3 smaller regular hexagons centered at 90, 210, 330 deg.
    Every edge is strictly at 30, 90, or 150 degrees.
    """
    # For each of the 3 ears at deg in (90, 210, 330), we trace the outer union
    # In polar/hex coordinates:
    # Main hex vertices: V0(90), V1(150), V2(210), V3(270), V4(330), V5(30)
    # Ear at 90 deg has center E0 = pt(cx, cy, ear_offset, 90), radius r_ear.
    # Its outer 3 vertices are at 150, 90, 30 deg relative to E0.
    # Its side edges (at 150->210 and 30->330) intersect the main hex edges!
    # Specifically, for ear at deg:
    #   Left-side vertical/angled edge goes from ear's (deg+60) vertex inward
    #   until it hits the main hex edge (from V_deg to V_{deg+60}).
    #   Let's compute the exact intersection using line-line intersection.
    def intersect(p1, p2, p3, p4):
        x1, y1 = p1; x2, y2 = p2
        x3, y3 = p3; x4, y4 = p4
        denom = (x1 - x2) * (y3 - y4) - (y1 - y2) * (x3 - x4)
        t = ((x1 - x3) * (y3 - y4) - (y1 - y3) * (x3 - x4)) / denom
        return (x1 + t * (x2 - x1), y1 + t * (y2 - y1))

    poly = []
    for deg in (90, 210, 330):
        # Main hex vertices around this ear:
        v_prev = pt(cx, cy, R_main, deg - 60)
        v_curr = pt(cx, cy, R_main, deg)
        v_next = pt(cx, cy, R_main, deg + 60)

        # Ear hex center & vertices
        ec = pt(cx, cy, ear_offset, deg)
        e_right = pt(ec[0], ec[1], r_ear, deg - 60)
        e_tip = pt(ec[0], ec[1], r_ear, deg)
        e_left = pt(ec[0], ec[1], r_ear, deg + 60)
        e_right_back = pt(ec[0], ec[1], r_ear, deg - 120)
        e_left_back = pt(ec[0], ec[1], r_ear, deg + 120)

        # Intersection of ear's right-back edge (e_right -> e_right_back) with main edge (v_prev -> v_curr)
        p_in_right = intersect(e_right, e_right_back, v_prev, v_curr)
        # Intersection of ear's left-back edge (e_left -> e_left_back) with main edge (v_curr -> v_next)
        p_in_left = intersect(e_left, e_left_back, v_curr, v_next)

        poly.extend([p_in_right, e_right, e_tip, e_left, p_in_left, v_next])

    return poly


def build_svg(dark=False):
    bg = "#0d0d0d" if dark else "#ffffff"
    ink = "#f5f5f5" if dark else "#111111"
    face = bg

    cx, cy = 50.0, 52.0  # slight vertical centering for 3-fold symmetry

    lines = [
        '<?xml version="1.0" encoding="UTF-8"?>',
        '<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024" viewBox="0 0 100 100" role="img" aria-label="Minecraft SCP Mod Icon">',
        f'  <rect width="100" height="100" fill="{bg}"/>',
    ]

    # 1. Outer clover-hexagon silhouette (exact match to sketch)
    outer_pts = outer_clover_hex(cx, cy, R_main=34.0, r_ear=11.5, ear_offset=32.5)
    lines.append(
        f'  <polygon points="{pts_str(outer_pts)}" fill="none" stroke="{ink}" '
        f'stroke-width="3.2" stroke-linejoin="miter"/>'
    )

    # 2. Inner regular hexagon (complete, passing through the 3 arrow shafts)
    r_inner = 23.0
    inner_pts = hex_verts(cx, cy, r_inner, 90)
    lines.append(
        f'  <polygon points="{pts_str(inner_pts)}" fill="none" stroke="{ink}" '
        f'stroke-width="3.0" stroke-linejoin="miter"/>'
    )

    # 3. Three inward arrows from inside the ears, crossing the inner hex vertices
    #    pointing toward the center (60-deg equilateral triangle heads)
    r_tip = 13.0
    head_len = 5.0
    head_hw = head_len / math.sqrt(3)
    tail_r = 35.5
    shaft_hw = 1.25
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

    # 4. Central Minecraft Block (regular hexagon divided into 3 60/120-deg rhombuses)
    r_cube = 9.5
    cv = hex_verts(cx, cy, r_cube, 90)
    C = (cx, cy)
    top_face = [cv[0], cv[5], C, cv[1]]
    left_face = [cv[1], C, cv[3], cv[2]]
    right_face = [cv[5], cv[4], cv[3], C]

    lines.append(f'  <g stroke="{ink}" stroke-width="1.6" stroke-linejoin="round" stroke-linecap="round">')
    lines.append(f'    <polygon points="{pts_str(left_face)}" fill="{face}"/>')
    lines.append(f'    <polygon points="{pts_str(right_face)}" fill="{face}"/>')
    lines.append(f'    <polygon points="{pts_str(top_face)}" fill="{face}"/>')
    lines.append('  </g>')

    lines.append('</svg>')
    return "\n".join(lines)


if __name__ == "__main__":
    for name, dark in [("scp_mc_sketch_light.svg", False), ("scp_mc_sketch_dark.svg", True)]:
        path = os.path.join(OUT, name)
        with open(path, "w", encoding="utf-8") as fh:
            fh.write(build_svg(dark=dark))
        print("wrote", path)
