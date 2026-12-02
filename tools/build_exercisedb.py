"""
build_exercisedb.py – erzeugt die App-Assets der Übungsdatenbank.

Quelle: free-exercise-db (github.com/yuhonas/free-exercise-db), Public Domain (Textdaten).
Bilder werden NICHT gebündelt, sondern von der App bei der Einrichtung geladen.

Aufruf:  python3 tools/build_exercisedb.py <pfad/zu/exercises.json>
"""
# ---------------- CONFIG ----------------
NAMES_DE_FILES = ["exercisedb/names_de_1.txt", "exercisedb/names_de_2.txt"]   # Reihenfolge = Reihenfolge in exercises.json
INSTRUCTIONS_DE_FILE = "exercisedb/instructions_de.json"                      # {id: [schritt, ...]}, optional
OUT_EN = "app/src/main/assets/exercisedb/exercises_en.json"
OUT_DE = "app/src/main/assets/exercisedb/exercises_de.json"
# -----------------------------------------
import json, os, sys

def main(src):
    data = json.load(open(src, encoding="utf-8"))
    names_de = []
    for f in NAMES_DE_FILES:
        names_de += [l.rstrip("\n") for l in open(f, encoding="utf-8") if l.strip()]
    if len(names_de) != len(data):
        sys.exit(f"Anzahl Namen DE ({len(names_de)}) != Übungen ({len(data)})")
    instr_de = json.load(open(INSTRUCTIONS_DE_FILE, encoding="utf-8")) if os.path.exists(INSTRUCTIONS_DE_FILE) else {}
    en = []
    de = {}
    for e, nde in zip(data, names_de):
        en.append({
            "id": e["id"], "name": e["name"], "force": e.get("force"), "level": e.get("level"),
            "mechanic": e.get("mechanic"), "equipment": e.get("equipment"),
            "primary": e.get("primaryMuscles", []), "secondary": e.get("secondaryMuscles", []),
            "category": e.get("category"), "images": e.get("images", []),
            "instructions": e.get("instructions", []),
        })
        de[e["id"]] = {"name": nde, "instructions": instr_de.get(e["id"], [])}
    os.makedirs(os.path.dirname(OUT_EN), exist_ok=True)
    json.dump(en, open(OUT_EN, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))
    json.dump(de, open(OUT_DE, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))
    print(f"{len(en)} Übungen geschrieben, {sum(1 for v in de.values() if v['instructions'])} mit deutscher Anleitung")

if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "exercises.json")
