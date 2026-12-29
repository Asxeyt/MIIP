#!/usr/bin/env python3
"""Windows DLL'ine giren Rust kütüphanelerinin lisanslarını THIRD_PARTY_LICENSES.txt'e yazar. Önce: source env.sh"""
import json, pathlib, subprocess
R = pathlib.Path(__file__).resolve().parent.parent
m = json.loads(subprocess.check_output(["cargo", "metadata", "--format-version", "1", "--locked", "--filter-platform", "x86_64-pc-windows-gnu"], cwd=R / "native"))
nodes = {n["id"]: n for n in m["resolve"]["nodes"]}; root = m["resolve"]["root"]; seen, todo = set(), [root]
while todo:
    i = todo.pop()
    if i in seen: continue
    seen.add(i)
    todo += [d["pkg"] for d in nodes[i]["deps"] if any(k["kind"] is None for k in d["dep_kinds"])]
out, texts, missing = ["MIIP includes the following Rust libraries.\n"], {}, []
for p in sorted((p for p in m["packages"] if p["id"] in seen - {root}), key=lambda p: p["name"]):
    name = f'{p["name"]} {p["version"]}'; out.append(f'{name} ({p["license"] or "see license text"}) {p["repository"] or ""}')
    files = [f for f in sorted(pathlib.Path(p["manifest_path"]).parent.iterdir()) if f.is_file() and f.name.upper().startswith(("LICENSE", "LICENCE", "COPYING", "NOTICE", "COPYRIGHT", "UNLICENSE"))]
    if not files: missing.append(name)
    for f in files: texts.setdefault(f.read_text(errors="replace").strip(), []).append(name)
for t, names in texts.items(): out.append("\n" + "=" * 78 + "\n" + ", ".join(dict.fromkeys(names)) + "\n" + "-" * 78 + "\n" + t)
(R / "THIRD_PARTY_LICENSES.txt").write_text("\n".join(out) + "\n")
print(len(seen) - 1, "kütüphane; lisans dosyası paketinde olmayan:", missing)
