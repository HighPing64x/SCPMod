# -*- coding: utf-8 -*-
import os
OUT = os.path.dirname(os.path.abspath(__file__))

def fnum(v): return ("%.3f"%v).rstrip("0").rstrip(".")

def cube(cx, cy, W, H, style, ink="#111", face="#fff"):
    T=(W+H)/2.0
    A=(cx,cy-T); B=(cx+W,cy-T+W*0.5); C=(cx,cy-T+W); D=(cx-W,cy-T+W*0.5)
    B2=(B[0],B[1]+H); C2=(C[0],C[1]+H); D2=(D[0],D[1]+H)
    def pts(*ps): return " ".join("%s,%s"%(fnum(p[0]),fnum(p[1])) for p in ps)
    stroke_num=max(0.8,W*0.06); stroke=fnum(stroke_num)
    topfill = ink if style=="solid" else face
    s=[f'<g stroke="{ink}" stroke-width="{stroke}" stroke-linejoin="round" stroke-linecap="round">']
    s.append(f'<polygon points="{pts(D,C,C2,D2)}" fill="{face}"/>')
    s.append(f'<polygon points="{pts(B,C,C2,B2)}" fill="{face}"/>')
    s.append(f'<polygon points="{pts(A,B,C,D)}" fill="{topfill}"/>')
    s.append('</g>')
    m=[]
    def sq(x,y,w,h,f): return f'<rect x="{fnum(x)}" y="{fnum(y)}" width="{fnum(w)}" height="{fnum(h)}" fill="{f}"/>'
    tcx=cx; tcy=A[1]+W*0.5
    if style in ("speckle","solid"):
        pf = face if style=="solid" else ink
        t=W*0.085
        # symmetric speckle on top (list u>=0, mirror)
        top=[(0.0,-0.6),(0.0,0.05),(0.0,0.62),(0.20,-0.32),(0.40,0.10),(0.18,0.42),(0.52,-0.02),(0.32,0.55),(0.62,-0.38),(0.10,-0.05)]
        for u,v in top:
            us=[u] if abs(u)<1e-9 else [u,-u]
            for uu in us:
                m.append(sq(tcx+uu*W-t/2, tcy+v*W*0.5-t/2, t,t,pf))
        # side speckle, mirrored
        lvx,lvy=(C[0]-D[0]),(C[1]-D[1]); rvx,rvy=(C[0]-B[0]),(C[1]-B[1])
        ptsl=[(0.15,0.15),(0.42,0.40),(0.68,0.62),(0.25,0.72),(0.58,0.20),(0.85,0.48),(0.10,0.52),(0.50,0.85)]
        for a,b in ptsl:
            m.append(sq(D[0]+a*lvx-t/2, D[1]+a*lvy+b*H-t/2, t,t,pf))
            m.append(sq(B[0]+a*rvx-t/2, B[1]+a*rvy+b*H-t/2, t,t,pf))
    if style=="fringe":
        # grass fringe: jagged strip near top of both side faces
        for (P,Q) in [(D,C),(B,C)]:
            vx,vy=Q[0]-P[0],Q[1]-P[1]
            n=6; dep=H*0.22
            path=[P]
            for i in range(1,n+1):
                a=i/n
                x=P[0]+a*vx; y=P[1]+a*vy
                path.append((x,y))
            # outer edge down
            strip=[(P[0],P[1]+dep)]
            for i in range(n,0,-1):
                a=i/n; x=P[0]+a*vx; y=P[1]+a*vy
                dd = dep*(0.55 if i%2 else 1.0)
                strip.append((x,y+dd))
            poly=path+strip
            m.append(f'<polygon points="{pts(*poly)}" fill="{ink}"/>')
    if style=="bevel":
        # thin inset line parallel to top face edges
        k=0.62
        Ai=(cx+(A[0]-cx)*k, (A[1]+ (cy-T+W*0.5)) )
        # simpler: inset diamond around top center
        c0=(cx, A[1]+W*0.5)
        def inpt(p,kk): return (cx+(p[0]-cx)*kk, c0[1]+(p[1]-c0[1])*kk)
        a2=inpt(A,k); b2=inpt(B,k); c3=inpt(C,k); d2=inpt(D,k)
        m.append(f'<polygon points="{pts(a2,b2,c3,d2)}" fill="none" stroke="{ink}" stroke-width="{fnum(stroke_num*0.5)}"/>')
    return "\n".join(s)+"\n"+"\n".join(m)

styles=["dots_current","speckle","fringe","bevel","solid"]
parts=['<svg xmlns="http://www.w3.org/2000/svg" width="1300" height="320" viewBox="0 0 1300 320"><rect width="1300" height="320" fill="#7a7a7a"/>']
for i,st in enumerate(styles):
    x=20+i*256
    parts.append(f'<g transform="translate({x},10)"><rect width="240" height="240" fill="#fff"/>')
    parts.append(cube(120,120,70,64,("speckle" if st=="dots_current" else st)))
    parts.append(f'<text x="120" y="270" text-anchor="middle" font-size="16" font-family="Arial">{st}</text></g>')
parts.append('</svg>')
open(os.path.join(OUT,"cube_test.svg"),"w",encoding="utf-8").write("\n".join(parts))
print("ok")
