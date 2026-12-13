from pathlib import Path
from xml.etree import ElementTree
import re
root=Path(__file__).resolve().parents[1]/"app/src/main"
for p in root.rglob("*.xml"):
    ElementTree.parse(p)
def keys(suffix):
    return {n.attrib['name'] for n in ElementTree.parse(root/f"res/values{suffix}/strings.xml").getroot()}
assert keys("")==keys("-kk")==keys("-ru")
for p in root.rglob("*.kt"):
    missing=set(re.findall(r'(?<!android\.)R\.string\.(\w+)',p.read_text()))-keys("")
    assert not missing,missing
rows=[line.split("|") for line in (root/"assets/films.psv").read_text().splitlines() if line]
assert len(rows)==150 and all(len(r)==7 and all(r) and 1888<=int(r[2])<=2026 for r in rows)
assert len({(r[1].casefold(),r[2]) for r in rows})==150
print("OK",len(rows),"movies",len(keys("")),"strings per locale")

import json
films=json.loads((root/'assets/cinema.json').read_text())
names=json.loads((root/'assets/people.json').read_text())
assert len(films)==len(rows)==150
assert len(set(x["id"] for x in films))==len(set(x["poster"] for x in films))==150
for x,r in zip(films,rows):
    assert [x["title"],str(x["year"]),x["story"]]==[r[1],r[2],r[6]]
    assert x['ru'] and x['russian'] and x['kazakh'] and x['minutes']>0
    assert r[0] in names and all(person in names for person in x['cast'])
    assert re.fullmatch(r"/[a-zA-Z0-9]+\.jpg",x['poster'])
print("Catalog OK",sum(bool(f.get("wide")) for f in films),"backdrops")
