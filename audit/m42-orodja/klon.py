# M42: py -3 klon.py <Teptač.json> <script.js> <izhod>: v klonu zamenja samo skripto in premor med udarci (40 -> 16); vse drugo ostane lastnikovo
import json,sys
src,js,out=sys.argv[1:4];t=open(src,encoding='utf-8').read();d=json.loads(t);tab=d['scripts']['tabs']
assert len(tab)==1 and d['rig']['model']=='teptac' and 'teptac' in ''.join(tab[0]['sourceLines'])
tab[0]['sourceLines']=open(js,encoding='utf-8').read().split('\n')
if d['stats']['attackInterval']==40:d['stats']['attackInterval']=16
open(out,'w',encoding='utf-8',newline='\n').write(json.dumps(d,ensure_ascii=False,indent=2)+('\n' if t.endswith('\n') else ''))
