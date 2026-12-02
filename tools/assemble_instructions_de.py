"""
assemble_instructions_de.py – baut exercisedb/instructions_de.json aus den Satz-Übersetzungen.

Vorgehen: Jeder englische Anleitungsschritt wird mit SPLIT_RE in Sätze geteilt,
jeder Satz über die Satzliste (sentences.json, Reihenfolge des ersten Auftretens)
auf seine deutsche Übersetzung abgebildet (Dateien "n|Deutsch"). Leere Übersetzungen
(Satzfragmente) werden übersprungen.

Aufruf (aus dem Projektroot):
  python3 tools/assemble_instructions_de.py <exercises.json> <übersetzungsordner>
"""
# ---------------- CONFIG ----------------
SPLIT_RE = r"(?<=[.!?])\s+"
OUT = "exercisedb/instructions_de.json"
# -----------------------------------------
import glob, json, os, re, sys


def load_translations(folder):
    tr = {}
    for f in sorted(glob.glob(os.path.join(folder, "de_*.txt"))):
        for line in open(f, encoding="utf-8"):
            line = line.rstrip("\n")
            if not line.strip():
                continue
            n, _, text = line.partition("|")
            tr[int(n)] = text.strip()
    return tr


def main(src, folder):
    data = json.load(open(src, encoding="utf-8"))
    tr = load_translations(folder)
    index, order = {}, []
    for e in data:
        for step in e.get("instructions", []):
            for s in re.split(SPLIT_RE, step.strip()):
                s = s.strip()
                if s and s not in index:
                    index[s] = len(order)
                    order.append(s)
    missing = [i for i in range(len(order)) if i not in tr]
    if missing:
        sys.exit(f"Fehlende Übersetzungen: {len(missing)} (z. B. {missing[:10]})")
    out = {}
    for e in data:
        steps = []
        for step in e.get("instructions", []):
            parts = [tr[index[s.strip()]] for s in re.split(SPLIT_RE, step.strip()) if s.strip()]
            text = " ".join(p for p in parts if p)
            if text:
                steps.append(text)
        if steps:
            out[e["id"]] = steps
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    json.dump(out, open(OUT, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print(f"{len(out)} Übungen, {len(order)} Sätze -> {OUT}")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2])
