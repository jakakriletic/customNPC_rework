"""make_growth.py <dela.json> <vikings.json> <viking_plan.js>: the growth of Skarnvik (new wall, houses, camps, their people) into the recipe of the village and the plan of its people."""
import json,sys
d=json.load(open(sys.argv[1]));p=sys.argv[2];r=json.load(open(p,encoding='utf8'))
have=[w['name'] for w in r['works']];r['works']+=[w for w in d['works'] if w['name'] not in have]
r['land']=[-600,160,-405,330];r['awake']=[-625,175,-345,240];r['thralls']['count']=20
for n in('Colm','Ronan','Aldred','Leofric','Tadhg','Wystan','Oswin','Donal','Eadric','Cormac'):
    if n not in r['thralls']['men']:r['thralls']['men'].append(n)
r['rounds']['works']+=[q for q in([-531,71,316,'site'],[-446,70,258,'site'],[-420,72,240,'site']) if q not in r['rounds']['works']]
json.dump(r,open(p,'w',encoding='utf8',newline='\n'),ensure_ascii=False)
p=sys.argv[3];head,_,body=open(p,encoding='ascii').read().partition('var PLAN = ');q=json.loads(body.rstrip().rstrip(';'))
q['cast'].update(d['cast']);q['growth']=d['growth'];open(p,'w',encoding='ascii',newline='\n').write(head+'var PLAN = '+json.dumps(q)+';\n')
print(len(r['works']),'del,',len(q['cast']),'ljudi')
