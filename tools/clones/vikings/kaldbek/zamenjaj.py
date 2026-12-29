import json
from dolga import longhouse
p=r'C:\Users\jakak\Desktop\Servers\novadvantura\world\customnpcs\villages\vikings.json';r=json.load(open(p,encoding='utf8'));w0=json.load(open(p.replace('.json','.state.json')))['work'];n=0
for i,w in enumerate(r['works']):
    if i<=w0 or not(w['name'].startswith('the house of') or w['name'] in('the second longhouse of the thralls','the barracks')) or w.get('style'):continue
    y0=min(c[2] for c in w['cells']);f=[c for c in w['cells'] if c[2]==y0];x0,x1=min(c[1] for c in f),max(c[1] for c in f);z0,z1=min(c[3] for c in f),max(c[3] for c in f)
    cx,cz=(x0+x1)//2,(z0+z1)//2;door=next(c for c in w['cells'] if w['palette'][c[0]].startswith('spruce_door') and int(w['palette'][c[0]].split()[1])<8)
    t=0 if door[1]==x1 else 2 if door[1]==x0 else 1 if door[3]==z1 else 3;a,b=x1-x0+1,z1-z0+1;L,D=(a,b) if t%2==0 else (b,a)
    d=longhouse(L,D,'dark' if n%2 else 'oak','bunk' if L>9 else 'home',seed=n).turn(t).at(cx,y0+1,cz);q=d.work(w['name']);q['cells']=[[int(v) for v in c] for c in q['cells']];q['style']='longhouse';r['works'][i]=q;n+=1;print(w['name'],L,D,'zasuk',t,len(w['cells']),'->',len(q['cells']))
json.dump(r,open(p,'w',encoding='utf8',newline='\n'),ensure_ascii=False);print('zamenjanih',n)
