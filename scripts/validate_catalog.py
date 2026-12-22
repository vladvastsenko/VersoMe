"""Validate authored IDs, localizations, scoring and reachability before Android build."""
import json, random
from pathlib import Path
from collections import Counter
catalog=json.loads((Path(__file__).resolve().parents[1]/"app/src/main/assets/catalog.json").read_text())
assert catalog["version"]>=1
ids=set()
def unique(item):
    assert item["id"] not in ids, item["id"]
    ids.add(item["id"])
def localized(value):
    assert {"en","ru"} <= set(value) <= set("en fi ru et sv nb da it fr es de pl lt lv nl pt cs sk hu ro bg hr sl el uk".split()) and all(isinstance(s,str) and s.strip() for s in value.values()), value
for u in catalog["universes"]:
    unique(u); localized(u["title"])
    world=Path(__file__).resolve().parents[1]/"app/src/main/assets/worlds"/(u["id"]+".webp")
    header=world.read_bytes()[:12]
    assert header[:4]==b"RIFF" and header[8:]==b"WEBP", world
    assert len({q["text"]["en"] for q in u["questions"]})==len(u["questions"])
    assert len({q["text"]["ru"] for q in u["questions"]})==len(u["questions"])
    assert len(u["characters"])>=2 and len(u["questions"])>=10
    for c in u["characters"]:
        unique(c)
        assert len(c["traits"])==6 and all(0<=x<=100 for x in c["traits"])
        portrait=Path(__file__).resolve().parents[1]/"app/src/main/assets/portraits"/(c["id"]+".webp")
        assert portrait.is_file() and portrait.stat().st_size>1000, portrait
        header=portrait.read_bytes()[:12]
        assert header[:4]==b"RIFF" and header[8:]==b"WEBP", portrait
        for k in ("type","origin","biography","power","strength","weakness","mission"): localized(c[k])
    for q in u["questions"]:
        unique(q); localized(q["text"]); assert len(q["answers"])==4
        for a in q["answers"]:
            unique(a); localized(a["text"])
            assert len(a["weights"])==6 and all(0<=v<=4 for v in a["weights"])
    rng=random.Random(384)
    hits=Counter()
    for _ in range(10000):
        qs=rng.sample(u["questions"],10); chosen=[rng.choice(q["answers"]) for q in qs]
        profile=[]
        for i in range(6):
            lo=sum(min(a["weights"][i] for a in q["answers"]) for q in qs)
            hi=sum(max(a["weights"][i] for a in q["answers"]) for q in qs)
            score=sum(a["weights"][i] for a in chosen)
            profile.append(int((score-lo)*100/(hi-lo)) if hi>lo else 50)
        distance=lambda c:sum(abs(a-b) for a,b in zip(c["traits"],profile))
        threshold={"legendary":100,"epic":180,"rare":250,"common":600}
        eligible=[c for c in u["characters"] if distance(c)<=threshold[c["rarity"]]]
        best=min(eligible or u["characters"],key=lambda c:(distance(c),c["id"]))
        hits[best["id"]]+=1
    assert set(hits)=={c["id"] for c in u["characters"]}, (u["id"],hits)
    print(u["id"],dict(hits))
print("Catalog valid:",len(catalog["universes"]),"worlds,",sum(len(u["characters"]) for u in catalog["universes"]),"characters,",sum(len(u["questions"]) for u in catalog["universes"]),"questions")
