#!/usr/bin/env python3
import os, re, sys, collections

ROOT = os.path.expanduser("~/voxelith")
SRC = ROOT + "/app/src/main/java"
OUT = ROOT + "/i18n"
CYR = re.compile("[А-Яа-яЁё]")
IDENT = re.compile(r"[A-Za-z_][A-Za-z0-9_]*")


def skip_char_literal(s, i):
    j = i + 1
    if j < len(s) and s[j] == "\\":
        j += 2
        while j < len(s) and s[j] != "'":
            j += 1
    else:
        j += 1
    return min(j + 1, len(s))


def find_expr_end(s, k):
    depth = 1
    while k < len(s):
        c = s[k]
        if c == '"':
            if s.startswith('"""', k):
                e = s.find('"""', k + 3)
                k = len(s) if e < 0 else e + 3
                continue
            k = parse_string(s, k)[0]
            continue
        if c == "'":
            k = skip_char_literal(s, k)
            continue
        if c == "{":
            depth += 1
        elif c == "}":
            depth -= 1
            if depth == 0:
                return k
        k += 1
    raise ValueError("unterminated template")


def parse_string(s, i):
    """s[i] это открывающая кавычка. Возвращает (индекс после закрывающей, части)."""
    j = i + 1
    parts, buf = [], []
    n = len(s)
    while j < n:
        c = s[j]
        if c == "\\":
            buf.append(s[j:j + 2])
            j += 2
            continue
        if c == '"':
            if buf:
                parts.append(("t", "".join(buf)))
            return j + 1, parts
        if c == "$" and j + 1 < n:
            if s[j + 1] == "{":
                e = find_expr_end(s, j + 2)
                if buf:
                    parts.append(("t", "".join(buf)))
                    buf = []
                parts.append(("e", s[j + 2:e], "{"))
                j = e + 1
                continue
            m = IDENT.match(s, j + 1)
            if m:
                if buf:
                    parts.append(("t", "".join(buf)))
                    buf = []
                parts.append(("e", m.group(0), "$"))
                j = m.end()
                continue
        if c == "\n":
            raise ValueError("newline in string")
        buf.append(c)
        j += 1
    raise ValueError("unterminated string")


def rebuild(parts):
    out = ['"']
    for p in parts:
        if p[0] == "t":
            out.append(p[1])
        elif p[2] == "$":
            out.append("$" + p[1])
        else:
            out.append("${" + p[1] + "}")
    out.append('"')
    return "".join(out)


def process(src, repl, note):
    """Обходит код, для каждого строкового литерала вызывает repl(parts, prefix). Выражения шаблонов обрабатываются рекурсивно."""
    out = []
    i, n = 0, len(src)
    while i < n:
        c = src[i]
        if src.startswith("//", i):
            e = src.find("\n", i)
            e = n if e < 0 else e
            out.append(src[i:e])
            i = e
            continue
        if src.startswith("/*", i):
            depth, j = 1, i + 2
            while j < n and depth:
                if src.startswith("/*", j):
                    depth += 1
                    j += 2
                elif src.startswith("*/", j):
                    depth -= 1
                    j += 2
                else:
                    j += 1
            out.append(src[i:j])
            i = j
            continue
        if src.startswith('"""', i):
            e = src.find('"""', i + 3)
            e = n if e < 0 else e + 3
            lit = src[i:e]
            if CYR.search(lit):
                note("raw", lit[:70].replace("\n", " "))
            out.append(lit)
            i = e
            continue
        if c == '"':
            end, parts = parse_string(src, i)
            parts = [("e", process(p[1], repl, note), p[2]) if p[0] == "e" else p for p in parts]
            prefix = src[src.rfind("\n", 0, i) + 1:i]
            r = repl(parts, prefix)
            out.append(rebuild(parts) if r is None else r)
            i = end
            continue
        if c == "'":
            e = skip_char_literal(src, i)
            out.append(src[i:e])
            i = e
            continue
        out.append(c)
        i += 1
    return "".join(out)


def make_key(parts):
    args, key = [], []
    for p in parts:
        if p[0] == "t":
            key.append(p[1])
        else:
            e = p[1].strip()
            if e not in args:
                args.append(e)
            key.append("{%d}" % args.index(e))
    return "".join(key), args


def has_cyr(parts):
    return any(p[0] == "t" and CYR.search(p[1]) for p in parts)


def skip_reason(parts, prefix):
    if "const val" in prefix:
        return "const"
    if re.search(r"@\w+(\.\w+)*\(\s*$", prefix):
        return "annotation"
    if any(p[0] == "t" and re.search(r"\{\d+\}", p[1]) for p in parts):
        return "braces"
    return None


def kt_files():
    for root, _, files in os.walk(SRC):
        for f in sorted(files):
            if f.endswith(".kt"):
                yield os.path.join(root, f)


def extract():
    found = collections.OrderedDict()
    skipped = []
    occurrences = 0
    errors = []
    for path in kt_files():
        name = os.path.basename(path)
        src = open(path, encoding="utf-8").read()

        def note(kind, text, name=name):
            skipped.append((kind, name, text))

        def repl(parts, prefix, name=name):
            nonlocal occurrences
            if not has_cyr(parts):
                return None
            key, args = make_key(parts)
            why = skip_reason(parts, prefix)
            if why:
                note(why, key)
                return None
            occurrences += 1
            found.setdefault(key, name)
            return None

        try:
            process(src, repl, note)
        except Exception as e:
            errors.append((name, str(e)))
    os.makedirs(OUT, exist_ok=True)
    with open(OUT + "/ru_list.tsv", "w", encoding="utf-8") as f:
        for i, (k, name) in enumerate(found.items(), 1):
            f.write("%04d\t%s\t%s\n" % (i, k.replace("\t", "\\t"), name))
    with open(OUT + "/skipped.txt", "w", encoding="utf-8") as f:
        for kind, name, text in skipped:
            f.write("%s\t%s\t%s\n" % (kind, name, text))
        for name, e in errors:
            f.write("error\t%s\t%s\n" % (name, e))
    withargs = sum(1 for k in found if re.search(r"\{\d+\}", k))
    print("вхождений для замены:", occurrences)
    print("уникальных строк:", len(found), " из них с подстановками:", withargs)
    print("пропущено:", len(skipped), dict(collections.Counter(k for k, _, _ in skipped)))
    print("ошибки разбора:", errors if errors else "нет")
    print("записано: i18n/ru_list.tsv, i18n/skipped.txt")


if __name__ == "__main__":
    if len(sys.argv) > 1 and sys.argv[1] == "extract":
        extract()
    else:
        print("использование: i18n.py extract")
