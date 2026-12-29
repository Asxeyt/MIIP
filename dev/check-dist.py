#!/usr/bin/env python3
"""dist/ içindeki yayın jar'larını denetler: hepsi var mı, Windows DLL'i güncel mi, test kodu sızmış mı, Java sürümü doğru mu."""
import hashlib, json, pathlib, sys, zipfile
R = pathlib.Path(__file__).resolve().parent.parent
V = (R / "VERSION").read_text().strip()
dll = hashlib.sha256((R / "core/src/main/resources/miip/native/miip-win-x64.dll").read_bytes()).digest()
want = {("forge", "1.12.2"): 8}
for mc, t in json.loads((R / "versions/modern/matrix.json").read_text()).items():
    for l in ("fabric", "forge", "neoforge"):
        if t[l]: want[l, mc] = t["java"]
bad = 0
def err(*a):
    global bad; bad += 1; print("HATA", *a)
for (l, mc), java in want.items():
    p = R / f"dist/MIIP-{l}-{mc}-{V}.jar"
    if not p.exists(): err(p.name, "yok"); continue
    z = zipfile.ZipFile(p); n = z.namelist()
    if hashlib.sha256(z.read("miip/native/miip-win-x64.dll")).digest() != dll: err(p.name, "DLL farklı")
    if [x for x in n if "AutoTest" in x or "DevDriver" in x or "DevWorld" in x or x.endswith(".dylib")]: err(p.name, "test dosyası içeriyor")
    meta = {"fabric": ["fabric.mod.json"], "forge": ["mcmod.info"] if mc == "1.12.2" else ["META-INF/mods.toml"],
            "neoforge": ["META-INF/neoforge.mods.toml", "META-INF/mods.toml"]}[l]
    if not any(m in n for m in meta): err(p.name, "mod bilgisi yok")
    j = max(int.from_bytes(z.read(x)[6:8], "big") - 44 for x in n if x.endswith(".class"))
    if j > java: err(p.name, f"Java {j} istiyor, oyun Java {java} kullanıyor")
extra = {p.name for p in (R / "dist").glob("*.jar")} - {f"MIIP-{l}-{mc}-{V}.jar" for l, mc in want}
if extra: err("fazladan", extra)
print(f"{len(want)} hedef, {bad} hata"); sys.exit(bool(bad))
