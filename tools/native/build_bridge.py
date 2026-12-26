import os, re, subprocess, shutil, sys
H = os.path.expanduser("~"); P = f"{H}/voxelith"
Z = f"{P}/reference-sources/ZalithLauncher2/ZalithLauncher/src/main/jni"
SR = f"{H}/android-sdk/ndk/25.2.9519653/toolchains/llvm/prebuilt/linux-x86_64/sysroot"
J = f"{P}/app/src/main/jniLibs/arm64-v8a"; O = f"{H}/vxnative3"; BH = f"{H}/vxbh"; T = f"{P}/tools/native"
WANT = ["driver_helper", "linkerhook", "pojavexec", "exithook", "pojavexec_awt"]
SHIM = f"{T}/zlbridge_shim.c"; LOGSHIM = f"{T}/vx_logshim.h"
def sh(c): return subprocess.run(c, shell=True, capture_output=True, text=True).stdout.strip()
hdr = sh(f"find {BH}/x -name bytehook.h | head -1"); blib = sh(f"find {BH}/x -path '*arm64-v8a*' -name libbytehook.so | head -1")
if not hdr or not blib: sys.exit("СТОП: нет bytehook в ~/vxbh")
if not os.path.exists(SHIM): sys.exit("СТОП: нет " + SHIM)
open(LOGSHIM, "w").write('''#ifndef VX_LOGSHIM_H
#define VX_LOGSHIM_H
#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif
#include <android/log.h>
#include <stdarg.h>
#include <stdio.h>
/* Зеркалит сообщения нативного моста в stderr (jvm_out.log): logcat приложения на этом устройстве их не отдаёт. */
static inline int vx_log_print(int prio, const char *tag, const char *fmt, ...) {
    char buf[1024];
    va_list ap; va_start(ap, fmt); vsnprintf(buf, sizeof buf, fmt, ap); va_end(ap);
    fprintf(stderr, "[%s] %s\\n", tag, buf);
    return __android_log_write(prio, tag, buf);
}
#define __android_log_print vx_log_print
#endif
''')
shutil.rmtree(O, ignore_errors=True); os.makedirs(O + "/obj"); shutil.copy(blib, O + "/libbytehook.so")
def run(cmd):
    r = subprocess.run(cmd, capture_output=True, text=True, cwd=Z); return r.returncode, r.stdout + r.stderr
lines, cur = [], ""
for raw in open(Z + "/Android.mk", encoding="utf-8").read().split("\n"):
    s = raw.rstrip()
    if s.endswith("\\"): cur += s[:-1] + " "; continue
    lines.append(cur + s); cur = ""
KEYS = {"LOCAL_SRC_FILES": "src", "LOCAL_CFLAGS": "cflags", "LOCAL_LDFLAGS": "ldflags", "LOCAL_LDLIBS": "ldlibs", "LOCAL_SHARED_LIBRARIES": "shared", "LOCAL_C_INCLUDES": "inc"}
mods, m = [], None
for ln in lines:
    t = ln.strip()
    if not t or t.startswith("#"): continue
    if re.match(r'include\s+\$\(CLEAR_VARS\)', t): m = {"name": None, "src": [], "cflags": [], "ldflags": [], "ldlibs": [], "shared": [], "inc": []}; continue
    if re.match(r'include\s+\$\(BUILD_SHARED_LIBRARY\)', t):
        if m and m["name"]: mods.append(m)
        m = None; continue
    if m is None: continue
    g = re.match(r'(LOCAL_[A-Z_]+)\s*(:=|\+=|=)\s*(.*)$', t)
    if not g: continue
    k, op, v = g.groups(); v = v.replace("$(LOCAL_PATH)/", "").replace("$(LOCAL_PATH)", ".")
    if k == "LOCAL_MODULE": m["name"] = v.strip(); continue
    if k in KEYS: m[KEYS[k]] = v.split() if op != "+=" else m[KEYS[k]] + v.split()
mods = [x for x in mods if x["name"] in WANT]
for x in mods:
    if x["name"] == "pojavexec": x["src"].append(SHIM)
    if x["name"] == "exithook":
        _src = open(Z + "/exit_hook.c", encoding="utf-8").read()
        _call = "create_sdl_dlopen_hooks(bytehook_hook_all_p);"
        if _src.count(_call) != 1 or "exit_hook.c" not in x["src"]: sys.exit("СТОП: exit_hook.c: якорь найден %d раз" % _src.count(_call))
        open(O + "/exit_hook_vx.c", "w", encoding="utf-8").write(_src.replace(_call, _call + " { void vx_install_log_hooks(bytehook_hook_all_fn); vx_install_log_hooks(bytehook_hook_all_p); }"))
        x["src"] = [O + "/exit_hook_vx.c" if _s == "exit_hook.c" else _s for _s in x["src"]] + [T + "/vx_loghook.c"]
CF = ["--no-default-config", "--target=aarch64-linux-android24", "--sysroot=" + SR, "-fPIC", "-O2", "-w", "-DANDROID", "-fstack-protector-strong", "-I" + Z, "-I" + os.path.dirname(hdr)]
LF = ["-shared", "-fuse-ld=lld", "--unwindlib=none", "-Wl,--no-undefined", "-Wl,-z,max-page-size=16384", "-Wl,-z,noexecstack"]
def build(m):
    name, objs, cpp = m["name"], [], False
    ap = lambda s: s if os.path.isabs(s) else f"{Z}/{s}"
    incs = sorted({f"-I{Z}/{os.path.dirname(s)}" for s in m["src"] if not os.path.isabs(s) and os.path.dirname(s)}) + [f"-I{Z}/{i}" for i in m["inc"]]
    extra = ["-include", LOGSHIM] if name == "pojavexec" else []
    for i, s in enumerate(m["src"]):
        isx = s.endswith((".cpp", ".cc")); cpp = cpp or isx
        pre = ["clang++", "-std=c++17", "-fno-exceptions", "-fno-rtti", "-nostdinc++", "-isystem", SR + "/usr/include/c++/v1"] if isx else ["clang"]
        rc, out = run(pre + CF + extra + incs + m["cflags"] + ["-c", ap(s), "-o", f"{O}/obj/{name}_{i}.o"])
        if rc: return "ОШИБКА компиляции " + os.path.basename(s) + ":\n" + "\n".join(out.splitlines()[:8])
        objs.append(f"{O}/obj/{name}_{i}.o")
    deps = [d for d in m["shared"] if d != "bytehook"]
    link = ["clang++" if cpp else "clang", "--no-default-config", "--target=aarch64-linux-android24", "--sysroot=" + SR] + LF + (["-nostdlib++"] if cpp else [])
    link += (["-rdynamic"] if "-rdynamic" in m["cflags"] else []) + m["ldflags"] + [f"-Wl,-soname,lib{name}.so", "-o", f"{O}/lib{name}.so"] + objs
    link += ["-L" + O] + [f"-l{d}" for d in deps] + (["-l:libbytehook.so"] if "bytehook" in m["shared"] else []) + m["ldlibs"]
    rc, out = run(link)
    return None if rc == 0 else "ОШИБКА линковки:\n" + "\n".join(out.splitlines()[:8])
names = {x["name"] for x in mods}; built, res, pending = set(), {}, list(mods); prog = True
while pending and prog:
    prog = False
    for x in list(pending):
        deps = [d for d in x["shared"] if d != "bytehook"]
        if any(d in names and d not in built for d in deps): continue
        pending.remove(x); prog = True
        e = build(x); res[x["name"]] = e or "собран"
        if not e: built.add(x["name"])
for x in pending: res[x["name"]] = "не собран (цикл)"
for n, r in res.items(): print(f"== {n}: {r}")
print("BUILD_BRIDGE_DONE")
