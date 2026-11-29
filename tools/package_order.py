#!/usr/bin/env python3
"""Package study-order tool. The source of truth is tools/curriculum.py.

  python3 tools/package_order.py check   # verify numbering, coverage, prerequisites point backwards, no cycles
  python3 tools/package_order.py docs    # (re)generate STUDY_ROADMAP.md and <module>/docs/study_order.md
  python3 tools/package_order.py renumber  # after inserting/reordering packages in curriculum.py: rename + rewrite refs

Rules enforced by ``check`` (exit code 1 on any violation):
  1. Coverage: every top-level package directory (main and test) is in the curriculum, and vice versa.
  2. Naming: directories are named pNN_<name> with NN = position in the module (module18: chNN names).
  3. Backward-only edges: a package may import (hard prerequisite) or list as concept prerequisite only packages
     with a LOWER number. That makes the graph a DAG by construction.
  4. No cycles: Tarjan SCC over code imports, as an independent check (also across nested sub-packages).
  5. Module prerequisites form a DAG.
"""
import os
import re
import sys
from collections import defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
sys.path.insert(0, HERE)
from curriculum import MILESTONES, MODULE_ORDER, MODULES, packages  # noqa: E402
import arabic_glossary  # noqa: E402

IMPORT = re.compile(r"^\s*import\s+(?:static\s+)?([\w.]+?)(?:\.\*)?\s*;", re.M)
PKG = re.compile(r"^\s*package\s+([\w.]+)\s*;", re.M)


def strip(src):
    src = re.sub(r"/\*.*?\*/", "", src, flags=re.S)
    src = re.sub(r"//[^\n]*", "", src)
    return re.sub(r'"(?:\\.|[^"\\])*"', '""', src)


def sources(module, sub="main"):
    base = os.path.join(ROOT, module, "src", sub, "java")
    for d, _, fs in os.walk(base):
        for f in fs:
            if f.endswith(".java"):
                yield os.path.join(d, f)


def code_edges(module):
    """{top_pkg: set(top_pkg)} from imports and inline fully-qualified names in src/main, plus the full
    package-level graph (for cycle detection across sub-packages)."""
    root = MODULES[module]["root"]
    full = defaultdict(set)
    files = [(f, open(f, encoding="utf-8").read()) for f in sources(module)]
    pkgs = {PKG.search(s).group(1) for _, s in files if PKG.search(s)}
    by_len = sorted(pkgs, key=len, reverse=True)
    inline = re.compile(r"\b((?:%s)\.[A-Z]\w*)" % "|".join(map(re.escape, by_len))) if pkgs else None
    for _, s in files:
        pm = PKG.search(s)
        if not pm:
            continue
        p, clean = pm.group(1), strip(s)
        refs = IMPORT.findall(clean) + (inline.findall(clean) if inline else [])
        for r in refs:
            for q in by_len:
                if r.startswith(q + ".") and r[len(q) + 1:][:1].isupper() and q != p:
                    full[p].add(q)
                    break
    def top(p):
        rest = p[len(root) + 1:] if p.startswith(root + ".") else ""
        return rest.split(".")[0] if rest else None
    tops = defaultdict(set)
    for p, qs in full.items():
        for q in qs:
            if top(p) and top(q) and top(p) != top(q):
                tops[top(p)].add(top(q))
    return tops, full, pkgs


def sccs(nodes, adj):
    index, low, on, stack, out, counter = {}, {}, set(), [], [], [0]
    sys.setrecursionlimit(10000)

    def visit(v):
        index[v] = low[v] = counter[0]
        counter[0] += 1
        stack.append(v)
        on.add(v)
        for w in adj.get(v, ()):
            if w not in index:
                visit(w)
                low[v] = min(low[v], low[w])
            elif w in on:
                low[v] = min(low[v], index[w])
        if low[v] == index[v]:
            comp = []
            while True:
                w = stack.pop()
                on.discard(w)
                comp.append(w)
                if w == v:
                    break
            out.append(comp)

    for v in nodes:
        if v not in index:
            visit(v)
    return [c for c in out if len(c) > 1]


def analyse(module):
    cfg = MODULES[module]
    plist = packages(module)
    num = {cur: n for n, cur, _, _ in plist}
    by_name = {e[0]: cur for _, cur, _, e in plist}
    tops, full, pkgs = code_edges(module)
    concept = {cur: [by_name[c] for c in e[3]] for _, cur, _, e in plist}
    errors = []
    for n, cur, _, e in plist:
        for c in e[3]:
            if c not in by_name:
                errors.append(f"{module}: {cur} lists unknown prerequisite '{c}'")
    rootpath = cfg["root"].replace(".", "/")
    for sub in ("main", "test"):
        base = os.path.join(ROOT, module, "src", sub, "java", rootpath)
        if not os.path.isdir(base):
            continue
        dirs = {d for d in os.listdir(base) if os.path.isdir(os.path.join(base, d))}
        for d in sorted(dirs - set(num)):
            errors.append(f"{module}/{sub}: package '{d}' is not in tools/curriculum.py (or misnumbered)")
        if sub == "main":
            for d in sorted(set(num) - dirs):
                errors.append(f"{module}: curriculum package '{d}' has no directory in src/main")
    for p, qs in tops.items():
        for q in qs:
            if p in num and q in num and num[q] >= num[p]:
                errors.append(f"{module}: {p} (#{num[p]}) imports {q} (#{num[q]}): prerequisite must have a lower number")
    for p, cs in concept.items():
        for q in cs:
            if num[q] >= num[p]:
                errors.append(f"{module}: {p} concept prerequisite {q} must have a lower number")
    for comp in sccs(sorted(pkgs), full):
        errors.append(f"{module}: package cycle {' <-> '.join(sorted(comp))}")
    return {"plist": plist, "num": num, "code": tops, "concept": concept, "errors": errors}


def module_order():
    adj = {m: MODULES[m]["requires"] for m in MODULES}
    errors = [f"module cycle: {c}" for c in sccs(list(MODULES), adj)]
    for m, rs in adj.items():
        errors += [f"{m}: requires unknown module {r}" for r in rs if r not in MODULES]
    order = list(MODULE_ORDER)
    if sorted(order) != sorted(MODULES):
        errors.append("MODULE_ORDER must list every module exactly once")
    pos = {m: i for i, m in enumerate(order)}
    for m, rs in adj.items():
        for r in rs:
            if r in pos and m in pos and pos[r] > pos[m]:
                errors.append(f"MODULE_ORDER: {m} comes before its prerequisite {r}")
    return order, errors


def check():
    order, errors = module_order()
    total = edges = 0
    for m in MODULES:
        a = analyse(m)
        errors += a["errors"]
        total += len(a["plist"])
        edges += sum(len(v) for v in a["code"].values())
    if sum(c for _, c, _ in MILESTONES) != len(MODULE_ORDER):
        errors.append("MILESTONES counts must add up to len(MODULE_ORDER)")
    if errors:
        print("\n".join(errors))
        print(f"FAILED: {len(errors)} problem(s)")
        return 1
    print(f"OK: {len(MODULES)} modules, {total} numbered packages, {edges} code-level package edges, "
          f"all prerequisites point backwards, no cycles.")
    return 0


# ----------------------------------------------------------------------------------------------------------------
def module_doc(module, a):
    cfg = MODULES[module]
    plist, code, concept = a["plist"], a["code"], a["concept"]
    title = {cur: e[1] for _, cur, _, e in plist}
    downstream = defaultdict(set)
    for p in title:
        for q in code.get(p, ()):
            downstream[q].add(p)
        for q in concept[p]:
            downstream[q].add(p)
    fqn = lambda cur: f"{cfg['root']}.{cur}"
    L = [f"# {module} - study order", "",
         "<!-- Generated by `python3 tools/package_order.py docs` from tools/curriculum.py. Edit the curriculum, not this file. -->",
         "", f"**{cfg['title']}.** Packages are numbered in dependency order: study them top to bottom. "
         "A package only depends on packages with a lower number.", ""]
    if cfg["requires"]:
        L += ["**Before this module:** " + ", ".join(f"[{r}](../../{r}/docs/study_order.md)" for r in cfg["requires"]), ""]
    L += ["**Legend:** *code* = imports it (hard prerequisite, verified by `tools/package_order.py check`); "
          "*concept* = needs the idea, not the code.", ""]
    # mermaid graph
    L += ["```mermaid", "flowchart LR"]
    for n, cur, si, e in plist:
        L.append(f'    {cur}["{n:02d} {e[0]}"]')
    for p in title:
        for q in sorted(code.get(p, ())):
            L.append(f"    {q} ==> {p}")
        for q in concept[p]:
            if q not in code.get(p, ()):
                L.append(f"    {q} -.-> {p}")
    L += ["```", "", "Thick arrows: code dependency. Dotted arrows: concept prerequisite.", ""]
    for si, (stage, checkpoint, _) in enumerate(cfg["stages"]):
        L += [f"## {stage}", ""]
        L += ["| # | Package | Introduces | Depends on | Used by |", "|---|---|---|---|---|"]
        for n, cur, s, e in plist:
            if s != si:
                continue
            deps = [f"`{q}` (code)" for q in sorted(code.get(cur, ()), key=a["num"].get)]
            deps += [f"`{q}`" for q in concept[cur] if q not in code.get(cur, ())]
            used = [f"`{q}`" for q in sorted(downstream[cur], key=a["num"].get)]
            L.append(f"| {n:02d} | `{fqn(cur)}`<br>{e[1]} | {e[2]} | {', '.join(deps) or 'none (entry point)'} | "
                     f"{', '.join(used) or '-'} |")
        L += ["", f"**Checkpoint before moving on:** {checkpoint}", ""]
    return "\n".join(L)


def docs():
    order, errors = module_order()
    if errors:
        print("\n".join(errors))
        return 1
    analyses = {m: analyse(m) for m in MODULES}
    for m, a in analyses.items():
        path = os.path.join(ROOT, m, "docs", "study_order.md")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        open(path, "w", encoding="utf-8").write(module_doc(m, a) + "\n")
        arabic_glossary.process(path)
    total = sum(len(a["plist"]) for a in analyses.values())
    edges = sum(sum(len(v) for v in a["code"].values()) for a in analyses.values())
    L = ["# Study roadmap", "",
         "<!-- Generated by `python3 tools/package_order.py docs` from tools/curriculum.py. Edit the curriculum, not this file. -->",
         "",
         "Every package inside every module is numbered in **dependency order**, so the file tree shows the study order.",
         "", "## Numbering convention", "",
         "| Rule | Detail |", "|---|---|",
         "| Package name | `pNN_<topic>`: two-digit position inside the module, underscore, the topic (e.g. `module09.p05_executors`). "
         "Java package names cannot start with a digit, hence the `p`. |",
         "| Sorting | Two digits sort correctly in file trees, IDEs, `ls`, Maven reports and docs tools. |",
         "| Scope | Only the top-level package under the module root is numbered. Nested packages (`p07_solid.dip.good`) "
         "inherit their parent's position. Test packages mirror main packages. |",
         "| Exception | module18 keeps `chNN` (Effective Java chapter numbers); it is already an ordered prefix. |",
         "| Order rule | A package may depend (by import or by concept) only on packages with a **lower** number. "
         "This makes the dependency graph a DAG by construction. |",
         "| Stages | Packages are grouped into stages: foundations, then dependent capabilities, then advanced/integration, then practice. "
         "Each stage ends with a checkpoint. |",
         "| Source of truth | `tools/curriculum.py`. `python3 tools/package_order.py check` enforces the rules; "
         "`... docs` regenerates this file and each `docs/study_order.md`. |",
         "", "## Dependency and cycle analysis", "",
         f"- {total} numbered packages across {len(MODULES)} modules.",
         f"- {edges} code-level dependencies between top-level packages; every one points to a lower number.",
         "- **No cycles** (Tarjan strongly-connected components over all package imports, including nested sub-packages). "
         "Nothing needed breaking: packages that share types already depend one way, from the dependent to the foundational package "
         "(e.g. `module08.p05_circuitbreaker` and `p06_response` depend on `p01_hierarchy`; `module16.p02_bankTransfer` and "
         "`p03_payment` depend on `p01_bank`).",
         "- If a future change introduces a cycle, break it by moving the shared contract (interface/record) into the "
         "lower-numbered package, or by decoupling through a port or an event, then re-run `check`.",
         "- Most packages are deliberately self-contained (one topic each), so the order is mostly driven by **concept** "
         "prerequisites, which are listed explicitly per package.",
         "", "## Module order", "",
         "Modules also have prerequisites. Recommended order (grouped into milestones; every prerequisite comes first):", "",
         "| Step | Module | Topic | Needs | Study map |", "|---|---|---|---|---|"]
    for i, m in enumerate(order, 1):
        cfg = MODULES[m]
        L.append(f"| {i} | {m} | {cfg['title']} | {', '.join(cfg['requires']) or '-'} | [{m}/docs/study_order.md]({m}/docs/study_order.md) |")
    L += ["", "Note: module04 (concurrent collections) assumes module09's threads and synchronisation, so it is studied right after module09.",
          "", "```mermaid", "flowchart LR"]
    for m in MODULES:
        for r in MODULES[m]["requires"]:
            L.append(f"    {r} --> {m}")
    L += ["```", "", "## Milestones", "",
          "| Milestone | Modules | Checkpoint |", "|---|---|---|"]
    i = 0
    for name, count, checkpoint in MILESTONES:
        L.append(f"| {name} | {', '.join(order[i:i + count])} | {checkpoint} |")
        i += count
    L += [
          "", "## Packages per module", "", "| Module | Packages in order |", "|---|---|"]
    for m in order:
        L.append(f"| [{m}]({m}/docs/study_order.md) | " + " → ".join(f"`{cur}`" for _, cur, _, _ in analyses[m]["plist"]) + " |")
    open(os.path.join(ROOT, "STUDY_ROADMAP.md"), "w", encoding="utf-8").write("\n".join(L) + "\n")
    arabic_glossary.process(os.path.join(ROOT, "STUDY_ROADMAP.md"))
    print(f"generated STUDY_ROADMAP.md and {len(MODULES)} study_order.md files")
    return 0


def renumber():
    """After inserting/reordering packages in curriculum.py: rename pNN_ directories (main + test) to their new
    numbers and rewrite references in Java sources and Markdown. Two-phase moves avoid p05->p06->p07 collisions."""
    md_files = [os.path.join(d, f) for d, _, fs in os.walk(ROOT) for f in fs
                if f.endswith(".md") and "/target/" not in d and "/.git" not in d]
    total = 0
    for module, cfg in MODULES.items():
        if cfg.get("prefix", True) is False:
            continue
        rootpath = cfg["root"].replace(".", "/")
        main = os.path.join(ROOT, module, "src", "main", "java", rootpath)
        existing = [d for d in os.listdir(main) if os.path.isdir(os.path.join(main, d))]
        mapping = {}
        for _, expected, _, e in packages(module):
            for d in existing:
                if re.fullmatch(r"p\d\d_" + re.escape(e[0]), d) and d != expected:
                    mapping[d] = expected
        if not mapping:
            continue
        token = re.compile(r"(?<![\w])(" + "|".join(map(re.escape, sorted(mapping, key=len, reverse=True))) + r")(?![\w])")
        classes = {old: {f[:-5] for f in os.listdir(os.path.join(main, old)) if f.endswith(".java")} for old in mapping}
        qualified = re.compile(r"(%s|%s)[./](%s)(?![\w])" % (re.escape(cfg["root"]), re.escape(rootpath),
                                                            "|".join(map(re.escape, mapping))))
        relative = re.compile(r"(?<![\w./])(%s)\.([A-Z]\w*)" % "|".join(map(re.escape, mapping)))
        own = [f for f in md_files if os.path.relpath(f, ROOT).split(os.sep)[0] == module]
        own += [os.path.join(d, f) for sub in ("main", "test")
                for d, _, fs in os.walk(os.path.join(ROOT, module, "src", sub, "java")) for f in fs if f.endswith(".java")]
        for f in set(own) | set(md_files):
            s = open(f, encoding="utf-8").read()
            if f in own:
                t = token.sub(lambda m: mapping[m.group(1)], s)
            else:
                t = qualified.sub(lambda m: m.group(1) + m.group(0)[len(m.group(1))] + mapping[m.group(2)], s)
                t = relative.sub(lambda m: (mapping[m.group(1)] if m.group(2) in classes[m.group(1)] else m.group(1))
                                 + "." + m.group(2), t)
            if t != s:
                open(f, "w", encoding="utf-8").write(t)
        for sub in ("main", "test"):
            base = os.path.join(ROOT, module, "src", sub, "java", rootpath)
            for old, new in mapping.items():
                if os.path.isdir(os.path.join(base, old)):
                    os.rename(os.path.join(base, old), os.path.join(base, "__renumber_" + new))
            for new in mapping.values():
                if os.path.isdir(os.path.join(base, "__renumber_" + new)):
                    os.rename(os.path.join(base, "__renumber_" + new), os.path.join(base, new))
        print(f"{module}: " + ", ".join(f"{o} -> {n}" for o, n in sorted(mapping.items())))
        total += len(mapping)
    print(f"renumbered {total} package(s)")
    return 0


if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else "check"
    sys.exit({"check": check, "docs": docs, "renumber": renumber}.get(cmd, lambda: (print(__doc__), 2)[1])())
