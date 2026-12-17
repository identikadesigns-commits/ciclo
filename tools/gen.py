"""Genera sprites (vector drawables + Sprites.java) y los layouts del widget por tema."""
import os, sys
ROOT = sys.argv[1]
RES = os.path.join(ROOT, "app/src/main/res")
JAVA = os.path.join(ROOT, "app/src/main/java/com/ciclo/app")

SP = {
    "fresita": ["...ss..ss...", "....ssss....", "..oossssoo..", ".offffffffo.", "ofwffffffffo",
                "offeffffeffo", "ofbffeeffbfo", ".ofdffffdfo.", "..offdfffo..", "...offffo...", "....oooo...."],
    "lunita": ["....oooo....", "..oowfffoo..", ".owwffffffo.", ".ofwffffdfo.", "offffffffffo", "offeffffeffo",
               "ofbffeeffbfo", "offffffffffo", ".offffffdfo.", ".offffffffo.", "..ooffffoo..", "....oooo...."],
    "michi": [".o........o.", ".oo......oo.", ".os" + "o" * 6 + "so.", "offffffffffo", "offffffffffo",
              "offeffffeffo", "ofbffeeffbfo", "offffffffffo", ".offffffffo.", "..oooooooo.."],
}
COL = {
    "fresita": dict(o="#7A2440", f="#FF5C7A", s="#5DBB63", d="#FFE08A", b="#FF9FB2", w="#FFFFFF", e="#7A2440"),
    "lunita": dict(o="#1C1940", f="#FFE9A8", s="#F2D27A", d="#F2D27A", b="#FFB6C8", w="#FFFFFF", e="#3A2F6B"),
    "michi": dict(o="#5B3A29", f="#FFCF96", s="#F7A1B5", d="#F7A1B5", b="#F7A1B5", w="#FFFFFF", e="#5B3A29"),
}
EYE = 5
W, H = 12, 13
for k, g in SP.items():
    assert all(len(r) == W for r in g), (k, [len(r) for r in g])


def expr(key, name, blink=False):
    g = [list(r) for r in SP[key]]
    if name != "mimos":
        g = [["f" if c == "b" else c for c in r] for r in g]
    if name == "mimos" or blink:
        for c in (2, 3, 8, 9):
            g[EYE][c] = "e"
    if name == "sorpresa":
        g[EYE + 2][5] = g[EYE + 2][6] = "e"
    return ["".join(r) for r in g]


def vector(key, grid, frame):
    h = len(grid)
    y0 = H - h - 1 + frame
    paths = {}
    for y, row in enumerate(grid):
        x = 0
        while x < W:
            ch = row[x]
            n = 1
            while x + n < W and row[x + n] == ch:
                n += 1
            if ch != ".":
                paths.setdefault(COL[key][ch], []).append(f"M{x},{y + y0}h{n}v1h-{n}z")
            x += n
    body = "\n".join(f'    <path android:fillColor="{c}" android:pathData="{"".join(p)}" />' for c, p in paths.items())
    return ('<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            f'    android:width="60dp" android:height="65dp" android:viewportWidth="{W}" android:viewportHeight="{H}">\n'
            f"{body}\n</vector>\n")


EXPRS = ["feliz", "mimos", "sorpresa"]
for k in SP:
    for e in EXPRS:
        for f in (0, 1):
            with open(os.path.join(RES, "drawable", f"mz_{k}_{e}_{f}.xml"), "w", encoding="utf-8") as fh:
                fh.write(vector(k, expr(k, e), f))

# ---- Sprites.java
lines = ["package com.ciclo.app;", "", "/** Generado por tools/gen.py: no editar a mano. */", "final class Sprites {", "",
         "    static String[] grid(String key, String expr, boolean blink) {",
         "        switch (key + \"_\" + expr + (blink ? \"_b\" : \"\")) {"]
for k in SP:
    for e in EXPRS:
        for b in (False, True):
            arr = ", ".join(f'"{r}"' for r in expr(k, e, b))
            lines.append(f'            case "{k}_{e}{"_b" if b else ""}": return new String[]{{{arr}}};')
lines += ["            default: return null;", "        }", "    }", "",
          "    static int color(String key, char c) {", "        switch (key) {"]
for k, cm in COL.items():
    lines.append(f'            case "{k}":')
    lines.append("                switch (c) {")
    for ch, hexv in cm.items():
        lines.append(f"                    case '{ch}': return 0xFF{hexv[1:]};")
    lines.append("                    default: return 0;")
    lines.append("                }")
lines += ["            default: return 0;", "        }", "    }", "}", ""]
with open(os.path.join(JAVA, "Sprites.java"), "w", encoding="utf-8") as fh:
    fh.write("\n".join(lines))

# ---- Widget por tema
THEMES = {
    "std": dict(bg="#2A1F2B", t="#F6EDEE", s="#CDB9BE", a="#E58A9A", oa="#2A1F2B", tr="#44364A", gh="#6A586B", m=None),
    "fresita": dict(bg="#FFE3EA", t="#7A2440", s="#9E5168", a="#FF8FAB", oa="#5A1630", tr="#FFC9D6", gh="#F59AB2", m="fresita"),
    "lunita": dict(bg="#2B2756", t="#F4F0FF", s="#BDB4EC", a="#B9A7FF", oa="#2B2756", tr="#423D7A", gh="#6B63AE", m="lunita"),
    "michi": dict(bg="#FFF4E4", t="#5B3A29", s="#8A6954", a="#F2A65A", oa="#4A2E1F", tr="#F6DDBD", gh="#E8BF94", m="michi"),
}
NS = 'xmlns:android="http://schemas.android.com/apk/res/android"'
for name, t in THEMES.items():
    d = os.path.join(RES, "drawable")
    open(os.path.join(d, f"wbg_{name}.xml"), "w").write(
        f'<shape {NS} android:shape="rectangle"><solid android:color="{t["bg"]}" /><corners android:radius="26dp" /></shape>\n')
    open(os.path.join(d, f"pill_{name}.xml"), "w").write(
        f'<shape {NS} android:shape="rectangle"><solid android:color="{t["a"]}" /><corners android:radius="999dp" /></shape>\n')
    open(os.path.join(d, f"ghost_{name}.xml"), "w").write(
        f'<shape {NS} android:shape="rectangle"><solid android:color="#00000000" /><stroke android:width="1.5dp" android:color="{t["gh"]}" /><corners android:radius="999dp" /></shape>\n')
    open(os.path.join(d, f"bar_{name}.xml"), "w").write(
        f'<layer-list {NS}>\n  <item android:id="@android:id/background"><shape><solid android:color="{t["tr"]}" /><corners android:radius="6dp" /></shape></item>\n'
        f'  <item android:id="@android:id/progress"><clip><shape><solid android:color="{t["a"]}" /><corners android:radius="6dp" /></shape></clip></item>\n</layer-list>\n')
    open(os.path.join(d, f"wbubble_{name}.xml"), "w").write(
        f'<shape {NS} android:shape="rectangle"><solid android:color="{t["tr"]}" /><corners android:radius="12dp" /></shape>\n')
    # Widget (estilo «personaje protagonista»): a la izquierda el anillo del ciclo (bitmap dibujado por RingArt)
    # con la mascota dentro; a la derecha la respuesta grande, su contexto, una frase y una sola acción.
    # Orden de lectura: número grande (1) → qué significa (2) → frase de la mascota (3) → botón (4).
    if t["m"]:
        center = f'''
            <ViewFlipper android:id="@+id/flip" android:layout_width="68dp" android:layout_height="68dp"
                android:layout_gravity="center" android:autoStart="true" android:flipInterval="900">
                <ImageView android:id="@+id/m0" android:layout_width="match_parent" android:layout_height="match_parent" />
                <ImageView android:id="@+id/m1" android:layout_width="match_parent" android:layout_height="match_parent" />
            </ViewFlipper>'''
    else:
        center = f'''
            <TextView android:id="@+id/center" android:layout_width="wrap_content" android:layout_height="wrap_content"
                android:layout_gravity="center" android:gravity="center" android:textSize="30sp" android:textStyle="bold"
                android:textColor="{t["t"]}" android:includeFontPadding="false" android:lineSpacingMultiplier="0.9" />'''
    layout = f'''<?xml version="1.0" encoding="utf-8"?>
<LinearLayout {NS}
    android:id="@+id/root" android:layout_width="match_parent" android:layout_height="match_parent"
    android:orientation="horizontal" android:gravity="center_vertical" android:padding="12dp"
    android:background="@drawable/wbg_{name}">
    <FrameLayout android:id="@+id/ringbox" android:layout_width="96dp" android:layout_height="96dp">
        <ImageView android:id="@+id/ring" android:layout_width="match_parent" android:layout_height="match_parent"
            android:scaleType="fitCenter" />{center}
    </FrameLayout>
    <LinearLayout android:layout_width="0dp" android:layout_weight="1" android:layout_height="wrap_content"
        android:layout_marginStart="12dp" android:orientation="vertical">
        <TextView android:id="@+id/title" android:layout_width="match_parent" android:layout_height="wrap_content"
            android:textSize="28sp" android:textStyle="bold" android:textColor="{t["t"]}" android:includeFontPadding="false"
            android:maxLines="1" android:ellipsize="end" />
        <TextView android:id="@+id/sub" android:layout_width="match_parent" android:layout_height="wrap_content"
            android:layout_marginTop="2dp" android:textSize="13sp" android:textColor="{t["s"]}" android:maxLines="1"
            android:ellipsize="end" />
        <TextView android:id="@+id/bubble" android:layout_width="wrap_content" android:layout_height="wrap_content"
            android:layout_marginTop="6dp" android:paddingStart="10dp" android:paddingEnd="10dp" android:paddingTop="4dp"
            android:paddingBottom="4dp" android:background="@drawable/wbubble_{name}" android:textSize="12sp"
            android:textColor="{t["t"]}" android:maxLines="1" android:ellipsize="end" />
        <TextView android:id="@+id/btn_main" android:layout_width="match_parent" android:layout_height="36dp"
            android:layout_marginTop="8dp" android:gravity="center" android:background="@drawable/pill_{name}"
            android:textColor="{t["oa"]}" android:textSize="14sp" android:textStyle="bold" />
    </LinearLayout>
</LinearLayout>
'''
    open(os.path.join(RES, "layout", f"widget_{name}.xml"), "w", encoding="utf-8").write(layout)
# ---- Noche (22–7 h): cielo azul noche con luna y estrellas de pixel detrás del widget
import random as _r
_r.seed(7)  # estrellas fijas: el mismo cielo en cada compilación
stars = []
VW, VH = 250, 110
for i in range(26):
    x, y = _r.randint(4, VW - 6), _r.randint(4, VH - 6)
    if 196 < x < 236 and 8 < y < 40:
        continue  # deja sitio a la luna
    big = _r.random() < 0.3
    col = "#FFF4C2" if _r.random() < 0.6 else "#FFFFFF"
    a = "0.9" if big else "0.55"
    if big:  # estrella en cruz de 3×3
        d = f"M{x},{y - 1}h1v3h-1z M{x - 1},{y}h3v1h-3z"
    else:
        d = f"M{x},{y}h1v1h-1z"
    stars.append(f'    <path android:fillColor="{col}" android:fillAlpha="{a}" android:pathData="{d}" />')
night = f"""<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="{VW}dp" android:height="{VH}dp" android:viewportWidth="{VW}" android:viewportHeight="{VH}">
    <path android:fillColor="#FFE9A8" android:pathData="M222,24m-11,0a11,11 0,1 1,22 0a11,11 0,1 1,-22 0" />
    <path android:fillColor="#1E1A45" android:pathData="M228,19m-10,0a10,10 0,1 1,20 0a10,10 0,1 1,-20 0" />
{chr(10).join(stars)}
</vector>
"""
d = os.path.join(RES, "drawable")
open(os.path.join(d, "stars_night.xml"), "w", encoding="utf-8").write(night)
open(os.path.join(d, "wbg_night.xml"), "w").write(
    f'<layer-list {NS}>\n  <item><shape android:shape="rectangle"><solid android:color="#1E1A45" /><corners android:radius="26dp" /></shape></item>\n'
    f'  <item android:drawable="@drawable/stars_night" />\n</layer-list>\n')
open(os.path.join(d, "wbubble_night.xml"), "w").write(
    f'<shape {NS} android:shape="rectangle"><solid android:color="#332E6E" /><corners android:radius="12dp" /></shape>\n')
print("ok")
