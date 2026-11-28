"""
Checks every affirmation against the Saheeh International text, word for word.

Each line of the draft is "surah:ayah|phrase". The phrase is matched as a run of whole
words inside the verse, ignoring case and punctuation, and the exact words of the
translation are taken from the verse itself (with any bracket that the run opens or
closes), so the app never shows wording that is not in the translation.

Usage: python -X utf8 check_affirmations.py draft.txt sahih_map.json out.json
"""
import json
import re
import sys

WORD = re.compile(r"[A-Za-z0-9']+")


def words(text):
    return [(m.group(0).lower().replace("'", ""), m.start(), m.end()) for m in WORD.finditer(text)]


def find(verse, phrase):
    v = words(verse)
    p = [w for w, _, _ in words(phrase)]
    if not p:
        return None
    for i in range(len(v) - len(p) + 1):
        if [w for w, _, _ in v[i:i + len(p)]] == p:
            start, end = v[i][1], v[i + len(p) - 1][2]
            # Keep a bracket the run opens or closes, and closing quotes.
            if verse.rfind("[", 0, start) > verse.rfind("]", 0, start):
                start = verse.rfind("[", 0, start)
            close = verse.find("]", end)
            if close != -1 and (verse.find("[", end) == -1 or verse.find("[", end) > close) and verse.rfind("[", 0, end) > verse.rfind("]", 0, end):
                end = close + 1
            while end < len(verse) and verse[end] in "\"”":
                end += 1
            if start > 0 and verse[start - 1] in "\"“":
                start -= 1
            return verse[start:end]
    return None


def main():
    draft, sahih_path, out_path = sys.argv[1:4]
    sahih = json.load(open(sahih_path, encoding="utf-8"))
    seen = set()
    out, bad = [], []
    for line in open(draft, encoding="utf-8"):
        line = line.strip()
        if not line or "|" not in line:
            continue
        ref, phrase = line.split("|", 1)
        verse = sahih.get(ref)
        found = find(verse, phrase) if verse else None
        if not found:
            bad.append((ref, phrase, verse))
            continue
        text = found[0].upper() + found[1:]
        text = text.rstrip(" ,;:-")
        key = (ref, text.lower())
        if key in seen:
            continue
        seen.add(key)
        s, a = ref.split(":")
        out.append({"surah": int(s), "ayah": int(a), "text": text})
    for ref, phrase, verse in bad:
        print(f"NO MATCH {ref}: {phrase}\n    verse: {verse}\n")
    print(f"matched {len(out)}, failed {len(bad)}")
    json.dump(out, open(out_path, "w", encoding="utf-8"), ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
