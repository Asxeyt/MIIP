#!/usr/bin/env python3
"""Gerçek launcher düzeninde iki oyunculu test (yalnızca geliştirme, macOS).

dev/playtest.py fabric 1.20.1 [forge 1.16.5 ...]   Jar: versions/modern/build/<yükleyici>-<sürüm>-autotest/libs
Oyun, yükleyicinin resmî kurucusuyla kurulur; jar mods/ klasörüne konur ve iki istemci buluşturulur.
"""
import json, os, pathlib, re, shutil, subprocess, sys, threading, time, urllib.request, zipfile
from concurrent.futures import ThreadPoolExecutor

ROOT = pathlib.Path(__file__).resolve().parent.parent
MC = ROOT / ".toolchain/mc"
JVMS = pathlib.Path.home() / "Library/Java/JavaVirtualMachines"
TABLE = json.loads((ROOT / "versions/modern/matrix.json").read_text())
LIMIT = int(os.environ.get("LIMIT", 300))

def key(v): return [int(x) for x in re.findall(r"\d+", v)]

def fetch(url, path=None):
    if path and path.exists() and path.stat().st_size: return
    for attempt in range(4):
        try:
            data = urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "mod-build-script"}), timeout=60).read()
            break
        except Exception:
            if attempt == 3: raise
            time.sleep(2)
    if path is None: return data
    path.parent.mkdir(parents=True, exist_ok=True)
    tmp = path.with_suffix(path.suffix + ".part"); tmp.write_bytes(data); tmp.rename(path)

def java_for(mc):
    # Forge 1.16.3/1.16.4, Java 8u321 ve sonrasında açılmıyor (modlauncher hatası, moddan bağımsız).
    if mc in ("1.16.3", "1.16.4"): return ROOT / ".toolchain/jdk8u312/jdk8u312-b07", "x86_64"
    j = TABLE.get(mc, {"java": 8})["java"]
    if j <= 8: return JVMS / "temurin-8.jdk", "x86_64"
    if j <= 17: return JVMS / "temurin-17-x64.jdk", "x86_64"
    return JVMS / f"temurin-{j}.jdk", "aarch64"

def allowed(rules, arch):
    ok = not rules
    for r in rules or []:
        if "features" in r: continue
        o = r.get("os", {})
        if o.get("name", "osx") != "osx" or "version" in o and not re.search(o["version"], "26.0"): continue
        if o.get("arch") and o["arch"] != {"x86_64": "x86_64", "aarch64": "arm64"}[arch]: continue
        ok = r["action"] == "allow"
    return ok

def maven_path(name):
    name, _, ext = name.partition("@")
    p = name.split(":")
    return f"{p[0].replace('.', '/')}/{p[1]}/{p[2]}/{p[1]}-{p[2]}{'-' + p[3] if len(p) > 3 else ''}.{ext or 'jar'}"

LOCK = threading.Lock()

def install(loader, mc):
    """Profili kurar, (profil kimliği, birleşik json) döndürür."""
    vj = MC / f"versions/{mc}/{mc}.json"
    if not vj.exists():
        man = json.loads(fetch("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))
        fetch(next(v["url"] for v in man["versions"] if v["id"] == mc), vj)
    base = json.loads(vj.read_text())
    fetch(base["downloads"]["client"]["url"], MC / f"versions/{mc}/{mc}.jar")
    (MC / "launcher_profiles.json").write_text('{"profiles":{}}')
    if loader == "fabric":
        pid = f"fabric-{mc}"
        pj = MC / f"versions/{pid}/{pid}.json"
        fetch(f"https://meta.fabricmc.net/v2/versions/loader/{mc}/0.20.1/profile/json", pj)
    else:
        full = "1.12.2-14.23.5.2864" if mc == "1.12.2" else TABLE[mc][loader]
        mark = MC / f"installed/{loader}-{full}"
        if not mark.exists():
            url = (f"https://maven.minecraftforge.net/net/minecraftforge/forge/{full}/forge-{full}-installer.jar" if loader == "forge"
                   else f"https://maven.neoforged.net/releases/net/neoforged/neoforge/{full}/neoforge-{full}-installer.jar")
            jar = MC / f"installers/{loader}-{full}.jar"; fetch(url, jar)
            pid = json.loads(zipfile.ZipFile(jar).read("version.json"))["id"]
            jh = JVMS / ("temurin-8.jdk" if TABLE.get(mc, {"java": 8})["java"] <= 8 else "temurin-21.jdk" if TABLE[mc]["java"] <= 21 else "temurin-25.jdk")
            r = subprocess.run([jh / "Contents/Home/bin/java", "-jar", jar, "--installClient", MC], cwd=jar.parent, capture_output=True, text=True)
            if r.returncode or not (MC / f"versions/{pid}/{pid}.json").exists():
                raise RuntimeError("kurucu: " + (r.stdout + r.stderr)[-600:])
            mark.parent.mkdir(exist_ok=True); mark.write_text(pid)
        pid = mark.read_text()
        pj = MC / f"versions/{pid}/{pid}.json"
    child = json.loads(pj.read_text())
    seen, libs = set(), []
    for l in child["libraries"] + base["libraries"]:
        p = l["name"].split("@")[0].split(":"); k = (p[0], p[1], p[3] if len(p) > 3 else "", bool(l.get("natives")), json.dumps(l.get("rules")))
        if k in seen: continue
        seen.add(k); libs.append(l)
    m = dict(base); m.update({k: v for k, v in child.items() if k not in ("libraries", "arguments")}); m["libraries"] = libs
    a = {"game": [], "jvm": []}
    for src in (base, child):
        for k in a: a[k] += src.get("arguments", {}).get(k, [])
    m["arguments"] = a
    own = MC / f"versions/{pid}/{pid}.jar"
    if not own.exists(): shutil.copy(MC / f"versions/{mc}/{mc}.jar", own)
    return pid, m

def prepare(loader, mc):
    pid, m = install(loader, mc)
    jh, arch = java_for(mc)
    natives = MC / f"natives/{mc}-{arch}"; natives.mkdir(parents=True, exist_ok=True)
    jobs, cp, unpack = [], [], []
    for l in m["libraries"]:
        if not allowed(l.get("rules"), arch): continue
        d = l.get("downloads", {})
        cls = l.get("natives", {}).get("osx")
        if cls and cls in d.get("classifiers", {}):
            c = d["classifiers"][cls]; p = MC / "libraries" / c["path"]; jobs.append((c["url"], p)); unpack.append(p)
        if "artifact" in d: rel, url = d["artifact"]["path"], d["artifact"].get("url")
        elif "downloads" in l or l.get("natives"): continue
        else: rel = maven_path(l["name"]); url = l.get("url", "https://libraries.minecraft.net/").rstrip("/") + "/" + rel
        p = MC / "libraries" / rel
        if url: jobs.append((url, p))
        if str(p) not in cp: cp.append(str(p))
    idx = MC / f"assets/indexes/{m['assetIndex']['id']}.json"
    fetch(m["assetIndex"]["url"], idx)
    for o in json.loads(idx.read_text())["objects"].values():
        h = o["hash"]; jobs.append((f"https://resources.download.minecraft.net/{h[:2]}/{h}", MC / f"assets/objects/{h[:2]}/{h}"))
    with ThreadPoolExecutor(24) as ex: list(ex.map(lambda j: fetch(*j), [j for j in dict.fromkeys(jobs) if not j[1].exists()]))
    for p in unpack:
        with zipfile.ZipFile(p) as z:
            for n in z.namelist():
                if n.endswith((".dylib", ".jnilib")): z.extract(n, natives)
    for f in natives.glob("*.jnilib"):
        if not f.with_suffix(".dylib").exists(): shutil.copy(f, f.with_suffix(".dylib"))
    if key(mc) < [1, 19] and key(mc) >= [1, 13]:
        # LWJGL 3.2'nin GLFW'si Apple işlemcili ekranlarda hata verir; yalnızca testte yenisi konur.
        # GLFW 3.3.10 resmî macOS paketi: github.com/glfw/glfw/releases
        shutil.copy(MC / "libglfw-3.3.10-x86_64.dylib", natives / "libglfw.dylib")
    cp.append(str(MC / f"versions/{pid}/{pid}.jar"))
    return pid, m, jh, arch, natives, cp

def command(ctx, game, name, extra):
    pid, m, jh, arch, natives, cp = ctx
    v = {"auth_player_name": name, "version_name": pid, "game_directory": str(game), "assets_root": str(MC / "assets"),
         "assets_index_name": m["assetIndex"]["id"], "auth_uuid": ("a" if name == "Ahmet" else "b") * 32, "auth_access_token": "0",
         "user_type": "legacy", "version_type": "release", "natives_directory": str(natives), "launcher_name": "miip-test",
         "launcher_version": "1", "classpath": ":".join(cp), "classpath_separator": ":", "library_directory": str(MC / "libraries"),
         "clientid": "0", "auth_xuid": "0", "user_properties": "{}", "auth_session": "0", "game_assets": str(MC / "assets")}
    sub = lambda s: re.sub(r"\$\{(\w+)\}", lambda x: v.get(x[1], x[0]), s)
    def flat(lst):
        for a in lst:
            if isinstance(a, str): yield sub(a)
            elif not any("features" in r for r in a["rules"]) and allowed(a["rules"], arch):
                val = a["value"]
                yield from map(sub, [val] if isinstance(val, str) else val)
    jvm = list(flat(m["arguments"]["jvm"])) if m["arguments"]["jvm"] else []
    if "-cp" not in jvm: jvm += [f"-Djava.library.path={natives}", "-cp", ":".join(cp)]
    if "-XstartOnFirstThread" not in jvm and key(pid.replace("fabric-", ""))[:2] != [1, 12]: jvm.insert(0, "-XstartOnFirstThread")
    game_args = [sub(x) for x in m["minecraftArguments"].split()] if m.get("minecraftArguments") else list(flat(m["arguments"]["game"]))
    # Forge 1.20.3 kütüphaneleri çalışma klasöründe arar; başlatıcıda orası .minecraft'tır, burada değil.
    if pid.startswith("1.20.3-forge"): jvm.insert(0, f"-DlibraryDirectory={MC / 'libraries'}")
    return [str(jh / "Contents/Home/bin/java"), "-Xmx2G"] + extra + jvm + [m["mainClass"]] + game_args + ["--width", "854", "--height", "480"]

def test(loader, mc):
    out = ROOT / f"build/playtest/{loader}-{mc}"; shutil.rmtree(out, ignore_errors=True); out.mkdir(parents=True)
    build = ROOT / (f"versions/modern/build/{loader}-{mc}-autotest/libs" if mc != "1.12.2" else "versions/forge-1.12.2/build-autotest-jar/libs")
    jars = [j for j in build.glob("MIIP-*.jar") if not re.search(r"-(dev|sources|shadow)\.jar$", j.name)]
    if len(jars) != 1: return f"JAR YOK {jars}"
    try:
        with LOCK: ctx = prepare(loader, mc)
    except Exception as e: return f"KURULUM: {e}"
    procs, logs = [], {}
    for role, name in (("host", "Ahmet"), ("join", "Mehmet")):
        g = out / role; (g / "mods").mkdir(parents=True); shutil.copy(jars[0], g / "mods")
        (g / "options.txt").write_text("lang:tr_tr\npauseOnLostFocus:false\nonboardAccessibility:false\nskipMultiplayerWarning:true\n"
                                       "tutorialStep:none\nsoundCategory_master:0.0\nmaxFps:30\nrenderDistance:4\nfullscreen:false\n")
        dylib = ROOT / f"core/build/dev-natives/miip-mac-{ctx[3]}.dylib"
        extra = [f"-Dmiip.autotest={role}", f"-Dmiip.autotest.dir={out}", f"-Dmiip.dir={out}/id-{role}", "-Dmiip.debug=true", f"-Dmiip.native={dylib}"]
        if ctx[3] == "x86_64": extra.append("-Dorg.lwjgl.system.allocator=system")  # eski jemalloc yeni macOS'ta çöküyor
        logs[role] = out / f"{role}.log"
        procs.append(subprocess.Popen(command(ctx, g, name, extra), cwd=g, stdout=open(logs[role], "w"), stderr=subprocess.STDOUT))
        time.sleep(3)
    end = time.time() + LIMIT
    while time.time() < end and all(p.poll() is None for p in procs): time.sleep(0.5)
    grace = time.time() + 40
    while time.time() < min(end, grace) and any(p.poll() is None for p in procs): time.sleep(0.5)
    for p in procs:
        if p.poll() is None: p.kill()
        p.wait()
    text = {r: f.read_text(errors="replace") for r, f in logs.items()}
    if all(f"PASS {r}" in text[r] for r in text): 
        shutil.rmtree(out / "host", ignore_errors=True); shutil.rmtree(out / "join", ignore_errors=True)
        return "PASS"
    last = {r: (re.findall(r"\[AUTOTEST\] (.*)", t) or ["hiç başlamadı"])[-1][:110] for r, t in text.items()}
    return "FAIL " + json.dumps(last, ensure_ascii=False)

def run(target, res, out):
    loader, mc = target
    while res:  # derleme kuyruğunun son sonucunu bekle
        m = re.findall(rf"^(OK|FAIL) +{loader} {re.escape(mc)}$", res.read_text(), re.M)
        if m and m[-1] == "OK": break
        if m and "BİTTİ" in res.read_text().splitlines()[-1]: line = f"DERLENMEDI {loader} {mc}"; break
        time.sleep(5)
    else: line = None
    t = time.time()
    if not (res and m[-1] == "FAIL"):
        r = test(loader, mc); line = f"{r[:4]} {loader} {mc} ({time.time() - t:.0f} sn) {r[4:]}"
    with open(out, "a") as f: f.write(line + "\n")
    print(line, flush=True)

if __name__ == "__main__":
    a = sys.argv[1:]
    OUT = ROOT / "build/playtest/results.txt"; OUT.parent.mkdir(parents=True, exist_ok=True)
    if a[0] == "--queue":  # jar'ı hazır olan her hedefi dener, daha önce geçenleri atlar
        passed = set(re.findall(r"^PASS (\S+ \S+)", OUT.read_text() if OUT.exists() else "", re.M))
        targets = [tuple(l.split()) for l in open(a[1]) if l.strip() and l.strip() not in passed]
        with ThreadPoolExecutor(int(os.environ.get("WORKERS", 2))) as ex:
            list(ex.map(lambda t: run(t, ROOT / "build/logs/results-build.txt", OUT), targets))
        print("BİTTİ")
    else:
        for t in zip(a[::2], a[1::2]): run(t, None, OUT)
