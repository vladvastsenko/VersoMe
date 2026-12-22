"""Audit UI dictionaries, stable content translation overlays and active-language coverage."""
import json,re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets"
SOURCE = ROOT / "app/src/main/java/fi/vladi/versome"
def unique_object(pairs):
    result = {}
    for key,value in pairs:
        assert key not in result, f"Duplicate JSON key: {key}"
        result[key] = value
    return result
def load(path):
    return json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=unique_object)
def registry():
    code = (SOURCE/"game/Languages.kt").read_text()
    names = set(re.findall(r'"([a-z]{2})"\s+to\s+"[^"]+"',code))
    enabled = set(re.findall(r'"([a-z]{2})"',re.search(r'private val enabledCodes = setOf\(([^)]*)\)',code).group(1)))
    assert len(names)==25 and {"en","ru"} <= enabled <= names
    return names,enabled
def content_fields(catalog):
    result={}
    def add(key,value):
        assert key not in result
        result[key]=value
    for u in catalog["universes"]:
        add(u["id"]+".title",u["title"])
        for c in u["characters"]:
            for f in ("type","origin","biography","power","strength","weakness","mission"):
                add(c["id"]+"."+f,c[f])
        for q in u["questions"]:
            add(q["id"]+".text",q["text"])
            for a in q["answers"]: add(a["id"]+".text",a["text"])
    return result
def packs(folder, locales):
    result={p.stem:load(p) for p in (ASSETS/folder).glob("*.json")}
    assert set(result)<=locales
    for locale, messages in result.items():
        assert isinstance(messages,dict) and all(isinstance(s,str) and s.strip() for s in messages.values()), locale
    return result
def audit():
    names,enabled=registry()
    enum=(SOURCE/"i18n/TextKey.kt").read_text()
    definition=dict((key,int(count or 0)) for key,count in re.findall(r'^    ([A-Z][A-Z_0-9]*)(?:\((\d+)\))?[,]?$',enum,re.M))
    assert definition
    references=set()
    for path in SOURCE.rglob("*.kt"):
        if path.name=="TextKey.kt": continue
        code=path.read_text()
        assert not re.search(r'\btr\(\s*lang\s*,\s*"',code), f"Inline bilingual UI text: {path}"
        references.update(re.findall(r'TextKey\.([A-Z][A-Z_0-9]*)',code))
    assert references==set(definition), ("missing/unused keys",references-set(definition),set(definition)-references)
    ui=packs("i18n",names)
    placeholder=re.compile(r'\{(\d+)\}')
    for locale,messages in ui.items():
        assert set(messages)<=set(definition), (locale,"unknown UI keys")
        for key,text in messages.items():
            assert {int(m) for m in placeholder.findall(text)}==set(range(definition[key])), (locale,key,"placeholders")
            assert not any(b in placeholder.sub("",text) for b in "{}"), (locale,key,"malformed placeholder")
    raw=content_fields(load(ASSETS/"catalog.json"))
    content=packs("catalog-i18n",names-{"en","ru"})
    for locale,messages in content.items():
        assert set(messages)<=set(raw), (locale,"unknown content IDs")
        for key,text in messages.items():
            assert raw[key].get(locale,text)==text, (locale,key,"conflicting translations")
    print("Language | UI keys | Catalog text fields | Selectable")
    for lang in sorted(names):
        translated=sum(lang in value or key in content.get(lang,{}) for key,value in raw.items())
        ui_count=len(ui.get(lang,{}))
        print(f"{lang:>2} | {ui_count:>4}/{len(definition)} | {translated:>4}/{len(raw)} | {'YES' if lang in enabled else 'NO'}")
        if lang in enabled:
            assert ui_count==len(definition) and translated==len(raw), f"Active language is incomplete: {lang}"
    print(f"Localization audit passed: {len(definition)} UI keys, {len(raw)} catalog fields, {len(enabled)} active languages.")
if __name__=="__main__":
    audit()
