"""Compile and validate the offline Turkish pack. No third-party dependencies."""
import json,sys,re
from pathlib import Path
base=Path(__file__).resolve().parents[1]
def read(name):
    value=(base/'course'/name).with_suffix('.txt').read_text(encoding='utf8').strip()
    assert '\ufffd' not in value and '\x00' not in value,name
    return value
def norm(s):
    return s.translate(str.maketrans('Iİ','ıi')).lower()
words={}
def add(entry):
    fields=entry.split('/')
    assert len(fields) in (3,4) and all(field.strip() for field in fields),entry
    tr,en,de,*parts=fields
    key=norm(tr)
    if key in words:
        assert words[key][1:]==[en,de,parts[0] if parts else ''],(key,words[key],fields)
    words.setdefault(key,[tr,en,de,parts[0] if parts else ''])
    return key
units=[]
for block in read('units').split('\n#\n'):
    title,*rows,gloss=block.splitlines()
    assert len(title.split('|'))==2 and all(s.strip() for s in title.split('|')),title
    assert len(rows)==6
    ids=[add(w) for w in gloss.split(';')]
    lessons=[l.split('|') for l in rows[:3]]
    stories=[l.split('|') for l in rows[3:]]
    assert all(len(l)==5 and all(s.strip() for s in l) for l in lessons)
    for story in stories:
        assert len(story)==3 and all(s.strip() for s in story)
        assert len({len(re.split(r'(?<=[.!?]) ', s)) for s in story})==1,story
        assert '  ' not in story[0],story
        for token in re.findall(r"[\w’]+",story[0]):
            assert norm(token) in words,token
    units.append(dict(title=title.split('|'),lessons=lessons,stories=stories,words=ids))
scenes=[]
for line in read('scenes').splitlines():
    en,de,gloss=line.split('|')
    assert en.strip() and de.strip(),line
    scenes.append(dict(title=[en,de],words=[add(w) for w in gloss.split(';')]))
assert len(units)==12 and len(scenes)==8
if (base/'course/vocabulary.txt').exists():
    for unit,line in zip(units,read('vocabulary').splitlines(),strict=True):
        for item in line.split(';'):
            key=add(item)
            if key not in unit['words']:unit['words'].append(key)
assert [len(scene['words']) for scene in scenes]==[8,5,6,6,6,6,6,6], 'Update Explore.kt for new scene regions'
for entry in read('stems').splitlines():
    add(entry)
for tr,en,de,parts in words.values():
    if parts:
        assert norm(parts.split('+')[0].split('>')[0]) in words,tr
checks=[]
stories=[s for u in units for s in u['stories']]
context=[{} for _ in stories]
for row in read('context').splitlines():
    number,tr,en,de=row.split('|')
    index=int(number)-1
    assert 0<=index<len(stories) and en.strip() and de.strip(),row
    tokens=' '.join(norm(token.strip('.,?!')) for token in stories[index][0].split())
    assert f' {norm(tr)} ' in f' {tokens} ' and norm(tr) not in context[index],row
    context[index][norm(tr)]=[en,de]
for story,line in zip(stories,read('comprehension').splitlines(),strict=True):
    correct,number,en,de=line.split('|')
    assert correct in ('0','1') and en.strip() and de.strip(),line
    index=int(number)-1
    assert 0<=index<len(re.split(r'(?<=[.!?]) ',story[0])),story
    checks.append(dict(correct=correct=='1',sentence=index,claim=[en,de]))
for unit in units:
    assert len(set(unit['words']))>=50,unit['title']
    assert sum(words[k][0] not in words[k][1:3] for k in set(unit['words']))>=30,unit['title']
    for lesson in unit['lessons']:
        example=norm(lesson[4])
        assert example in words or all(token in words for token in example.split()),example
def grammar_topic(block,unit):
    rows=[line.split('|') for line in block.splitlines()]
    assert [len(row) for row in rows]==[3,2,5,5,2,1,2,8,8,8],rows[0]
    anchor=rows[0][2]
    matches=[(i,j) for i,story in enumerate(unit['stories'])
             for j,token in enumerate(story[0].split()) if norm(token.strip('.,?!'))==norm(anchor)]
    assert matches,anchor
    story,position=matches[0]
    assert all(field.strip() for row in rows for field in row),rows[0]
    examples=[]
    for marked,en,de,en_parts,de_parts in rows[2:4]:
        before,focus,after=re.fullmatch(r'([^\[\]]*)\[([^\[\]]+)\]([^\[\]]*)',marked).groups()
        parts=re.split(r'[+ ]',focus)
        gloss=[en_parts.split('+'),de_parts.split('+')]
        assert all(parts) and all(len(g)==len(parts) and all(g) for g in gloss),marked
        examples.append(dict(before=before,focus=focus.replace('+',''),after=after,
                             translation=[en,de],parts=parts,gloss=gloss))
    questions=[]
    for prompt,answer,b,c,en,de,why_en,why_de in rows[7:]:
        assert prompt.count('___')==1 and len({answer,b,c})==3,prompt
        questions.append(dict(prompt=prompt,options=[answer,b,c],translation=[en,de],why=[why_en,why_de]))
    return dict(title=rows[0][:2],story=story,position=position,intro=rows[1],examples=examples,detail=rows[4],
                forms=rows[5][0].split(';'),note=rows[6],questions=questions)

grammar=[grammar_topic(block,unit) for block,unit in zip(read('grammar').split('\n#\n'),units,strict=True)]
assert len(grammar)==len(units)
# Existing Room snapshots and JSON backups store these offsets. Fail before
# publishing a change that would map old progress onto different material.
references=[dict(lesson=l[4],story=s[0],grammar=q['prompt'])
            for u,g in zip(units,grammar,strict=True)
            for l,s,q in zip(u['lessons'],u['stories'],g['questions'],strict=True)]
saved=json.loads((base/'course/progress-v1.json').read_text(encoding='utf8'))
assert references==saved,'Progress references changed. Migrate saved progress before changing the v1 mapping.'
pack=dict(version=1,units=units,words=words,scenes=scenes,grammar=grammar,checks=checks,context=context)
output=base/'app/src/main/assets/tr.json'
content=json.dumps(pack,ensure_ascii=False,indent=1)+'\n'
if '--write' in sys.argv:output.write_text(content,encoding='utf8')
assert output.read_text(encoding='utf8')==content,'Run python tools/check.py --write'
print(len(words),'entries,',len(units),'units,',len(scenes),'scenes')
