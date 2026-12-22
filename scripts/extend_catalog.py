"""Append authored hero/villain packs without modifying original characters or questions."""
import json, random
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
P = ROOT / "app/src/main/assets/catalog.json"
CATALOG = json.loads(P.read_text())
if CATALOG["version"] > 2:
    raise SystemExit("Use the latest catalog extension script; this would downgrade the catalog.")
# Preserve v1 records exactly. Re-running replaces only these two packs.
CATALOG["universes"] = [u for u in CATALOG["universes"] if u["id"] not in ("heroes", "villains")]
KEYS = ["type","origin","biography","power","strength","weakness","mission"]
BASES = [[4,1,4,1,2,1], [3,4,2,1,3,4], [2,2,1,4,1,1], [1,1,1,2,4,0]]
# Profiles represent dominant or hybrid response strategies, not independent random rolls.
MIXES = [[7,1,1,1],[1,7,1,1],[1,1,7,1],[1,1,1,7],
         [4,4,1,1],[4,1,4,1],[1,4,1,4],[1,4,4,1],[4,1,1,4],[5,4,0,1]]
# Distinguish the last character from the other creative-adventurous profile:
# Mirth/Jester are a bold chaotic blend with a more extreme adventure preference.
MIXES[-1] = [3,6,1,0]
def local(s):
    en, ru = s.split("~")
    assert en.strip() and ru.strip()
    return dict(en=en.strip(),ru=ru.strip())
def lines(file):
    return [s.strip().split("|") for s in (ROOT/"content"/file).read_text().splitlines() if s.strip() and not s.startswith("#")]
for id, title, symbol, color in [
    ("heroes","Superheroes~Супергерои","🦸","#45DAD1"),
    ("villains","Supervillains~Суперзлодеи","🎭","#DA82EF")
]:
    rng=random.Random(id+"-v2")
    questions=[]
    for i, row in enumerate(lines(id+"-questions.txt"),1):
        assert len(row)==5,row
        prompt,*options=row
        answers=[]
        for j,option in enumerate(options):
            # Vary intensity by question, keeping the response strategy stable.
            weights=[max(0,min(4,v+rng.choice([-1,0,0,0,1]))) for v in BASES[j]]
            answers.append(dict(id=f"{id}-q{i:02}-a{j+1}",text=local(option),weights=weights))
        questions.append(dict(id=f"{id}-q{i:02}",text=local(prompt),answers=answers))
    chars=[]
    for row,mix in zip(lines(id+".txt"),MIXES,strict=True):
        cid,name,rarity,csymbol,*fields=row
        assert len(fields)==7,row
        traits=[]
        for axis in range(6):
            lo=sum(min(a["weights"][axis] for a in q["answers"]) for q in questions)
            hi=sum(max(a["weights"][axis] for a in q["answers"]) for q in questions)
            score=sum(sum(a["weights"][axis]*mix[j]/10 for j,a in enumerate(q["answers"])) for q in questions)
            traits.append(round(100*(score-lo)/(hi-lo)) if hi>lo else 50)
        chars.append(dict(id=cid,name=name,rarity=rarity,symbol=csymbol,traits=traits,**{k:local(v) for k,v in zip(KEYS,fields)}))
    assert len(chars)==10 and len(questions)==30
    CATALOG["universes"].append(dict(id=id,title=local(title),symbol=symbol,color=color,characters=chars,questions=questions))
CATALOG["version"]=2
P.write_text(json.dumps(CATALOG,ensure_ascii=False,indent=2)+"\n")
