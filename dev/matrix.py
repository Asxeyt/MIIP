#!/usr/bin/env python3
"""Desteklenen Minecraft sürümü x yükleyici tablosunu resmî kaynaklardan üretir (versions/modern/matrix.json)."""
import json, re, urllib.request, pathlib
def get(u):
    return urllib.request.urlopen(urllib.request.Request(u, headers={"User-Agent": "mod-build-script"}), timeout=60).read().decode()
def key(v): return [int(x) for x in re.findall(r"\d+", v)]
man = json.loads(get("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))
rel = {v["id"]: v["url"] for v in man["versions"] if v["type"] == "release" and key(v["id"]) >= [1, 14, 4]}
fabric = {v["version"] for v in json.loads(get("https://meta.fabricmc.net/v2/versions/game")) if v["stable"]}
def maven(u): return re.findall(r"<version>([^<]+)", get(u))
forge = {}
for v in maven("https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml"):
    mc, _, f = v.partition("-")
    if mc in rel and (mc not in forge or key(f) > key(forge[mc].split("-", 1)[1])): forge[mc] = v
neo = {}
for v in maven("https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml"):
    if not re.match(r"^\d+\.\d+\.\d+(\.\d+)?(-beta)?$", v): continue
    p = v.replace("-beta", "").split(".")
    if int(p[0]) >= 26: mc = ".".join(p[:3]) if p[2] != "0" else ".".join(p[:2])
    else: mc = "1." + (p[0] if p[1] == "0" else p[0] + "." + p[1])
    if mc in rel and (mc not in neo or ("-beta" not in v, key(v)) > ("-beta" not in neo[mc], key(neo[mc]))): neo[mc] = v
out = {}
for mc in sorted(rel, key=key):
    j = json.loads(get(rel[mc])).get("javaVersion", {}).get("majorVersion", 8)
    out[mc] = {"java": j, "fabric": mc in fabric, "forge": forge.get(mc), "neoforge": neo.get(mc)}
p = pathlib.Path(__file__).parent.parent / "versions/modern/matrix.json"
p.parent.mkdir(exist_ok=True); p.write_text(json.dumps(out, indent=1))
for k, v in out.items(): print(k, v)
print(sum(bool(v[l]) for v in out.values() for l in ("fabric", "forge", "neoforge")), "hedef")
