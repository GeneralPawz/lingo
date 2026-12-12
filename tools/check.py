"""Compile and validate the offline Turkish pack. No third-party dependencies."""
import json,sys,re
from pathlib import Path
base=Path(__file__).resolve().parents[1]
def read(name):
    return (base/'course'/name).with_suffix('.txt').read_text(encoding='utf8').strip()
def norm(s):
    return s.translate(str.maketrans('Iİ','ıi')).lower()
words={}
def add(entry):
    fields=entry.split('/')
    assert len(fields) in (3,4) and all(fields),entry
    tr,en,de,*parts=fields
    key=norm(tr)
    words.setdefault(key,[tr,en,de,parts[0] if parts else ''])
    return key
units=[]
for block in read('units').split('\n#\n'):
    title,*rows,gloss=block.splitlines()
    assert len(rows)==6
    ids=[add(w) for w in gloss.split(';')]
    lessons=[l.split('|') for l in rows[:3]]
    stories=[l.split('|') for l in rows[3:]]
    assert all(len(l)==5 and all(l) for l in lessons)
    for story in stories:
        assert len(story)==3 and all(story)
        for token in re.findall(r"[\w’]+",story[0]):
            assert norm(token) in words,token
    units.append(dict(title=title.split('|'),lessons=lessons,stories=stories,words=ids))
scenes=[]
for line in read('scenes').splitlines():
    en,de,gloss=line.split('|')
    scenes.append(dict(title=[en,de],words=[add(w) for w in gloss.split(';')]))
assert len(units)==12 and len(scenes)==8
if (base/'course/vocabulary.txt').exists():
    for unit,line in zip(units,read('vocabulary').splitlines(),strict=True):
        for item in line.split(';'):
            key=add(item)
            if key not in unit['words']:unit['words'].append(key)
pack=dict(version=1,units=units,words=words,scenes=scenes)
output=base/'app/src/main/assets/tr.json'
content=json.dumps(pack,ensure_ascii=False,indent=1)+'\n'
if '--write' in sys.argv:output.write_text(content,encoding='utf8')
assert output.read_text(encoding='utf8')==content,'Run python tools/check.py --write'
print(len(words),'entries,',len(units),'units,',len(scenes),'scenes')
