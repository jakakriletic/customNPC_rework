# izpit.py [samo=g1,m2]: trije liki hkrati, vsak s svojim igralcem brez zaslona, dobijo igralske naloge v navadnem jeziku; izid presodi svet, ne njihova beseda.
import re,sys,time,threading,os
open('../m35-orodja/izpit.pid','w').write(str(os.getpid()))
K='../m27-streznik';LOG=K+'/tek.log';BOX=K+'/ukazi';lock=threading.Lock()
def send(*c):
    with lock:
        while os.path.exists(BOX):time.sleep(.05)
        open(BOX+'.new','w',encoding='utf8',newline='\n').write('\n'.join(c)+'\n');os.replace(BOX+'.new',BOX)
        while os.path.exists(BOX):time.sleep(.05)
def size():return os.path.getsize(LOG)
def since(a):
    with open(LOG,'rb') as f:f.seek(a);return f.read().decode('utf8','replace')
def ask(c,rx,t=4):
    a=size();send(c);e=time.time()+t
    while time.time()<e:
        m=re.search(rx,since(a))
        if m:return m
        time.sleep(.1)
def slots(p):
    m=ask(f'rwdiag player {p} slots',r'RWTEST slots(.*)');d={}
    for n,i in re.findall(r':(\d+)x([a-z_.]+)',m.group(1) if m else ''):d[i]=d.get(i,0)+int(n)
    return d
def block(x,y,z,b):return bool(ask(f'testforblock {x} {y} {z} {b}',r'(Successfully found the block)|(The block at %d,%d,%d is)'%(x,y,z)).group(1))
def count(sel):
    a=size();send(f'testfor {sel}');time.sleep(.6);t=since(a);return len(re.findall(r'\]: Found ',t))
out=[]
def run(who,p,say,check,limit,before=None,ident='',settle=0):
    if ONLY and ident not in ONLY:return
    if before:before();time.sleep(1)
    a=size();t0=time.time();send(f'rwdiag player {p} say {say}');ok=False
    while time.time()-t0<limit:
        time.sleep(2)
        try:
            if check():ok=True;break
        except AttributeError:pass
    dt=time.time()-t0;time.sleep(settle or 4);t=since(a)
    l=[re.sub(r'^.*RWSOUL ','',x)[:330] for x in t.split('\n') if f'RWSOUL {who} ' in x and 'opens his mind' not in x]
    with lock:
        print(f'\n[{ident}] {"USPEL" if ok else "PADEL"} {dt:.0f} s: {say}');[print('    ',x) for x in l[:14]];sys.stdout.flush()
    out.append((ident,ok,dt))
ONLY=[x for a in sys.argv[1:] if a.startswith('samo=') for x in a[5:].split(',')]
def ground(x,z):
    m=ask(f'rwdiag player x ground {x} {z}',r'RWTEST ground (-?\d+)');return int(m.group(1))
def land(n):
    'Suha trava v gozdu ali na ravnini, vsaj 120 narazen.'
    got=[]
    for r in range(0,700,64):
        for x,z in sorted({(i,j) for i in range(-r,r+1,64) for j in range(-r,r+1,64) if max(abs(i),abs(j))==r}):
            if any(abs(x-a)+abs(z-b)<128 for a,b in got):continue
            m=ask(f'rwdiag player x ground {x} {z}',r'RWTEST ground (-?\d+) (\w+) (\w+)')
            if not m or m.group(2)!='grass' or not re.search('forest|plains' if got else 'forest',m.group(3)):continue
            h=[ask(f'rwdiag player x ground {x+a} {z+b}',r'RWTEST ground (-?\d+) (\w+)') for a,b in((8,0),(-8,0),(0,8),(0,-8))]
            if all(k and k.group(2)=='grass' and abs(int(k.group(1))-int(m.group(1)))<3 for k in h):
                got.append((x,z));print('kraj',x,z,m.group(3))
                if len(got)==n:return got
def many(p,b,r=16):return int(ask(f'rwdiag player {p} blocks {b} {r}',r'RWTEST blocks (\d+)').group(1))
BASE={}
def pit(p):return int(ask(f'rwdiag player {p} pit 14',r'RWTEST pit (\d+)').group(1))
def zero2(p,b,r):BASE[b]=many(p,b,r)
def zero(p,b):BASE[b]=many(p,b)
def site(name,who,p,X,Z):
    send(f'rwdiag player {p} join {X} {Z} creative');time.sleep(3);y=ground(X,Z);send(f'tp {p} {X} {y} {Z}')
    if not ask(f'soul list',r'\('+who+r'\)',1.5):send(f'soul new {who} {X+2} {y} {Z+1}');time.sleep(2)
    else:send(f'tp @e[name={name}] {X+2} {y} {Z+1}')
    send(f'soul lord {name} {p}',f'rwdiag player {p} slots');return y
def G():
    n,p='Gregor','Ana';X,Z=KRAJ[0];y=site(n,'gregor',p,X,Z)
    log=lambda:sum(v for k,v in slots(p).items() if 'log' in k)
    c=lambda:send(f'setblock {X+4} {y} {Z+3} air',f'setblock {X+4} {y} {Z+3} chest 0 replace {{Items:[{{Slot:3b,id:"minecraft:gold_ingot",Count:5b,Damage:0s}}]}}')
    run('gregor',p,'Gregor, nasekaj osem kosov lesa in mi jih prinesi.',lambda:log()>=8,170,ident='g1')
    run('gregor',p,'Gregor, izdelaj mi kamnit kramp in mi ga daj.',lambda:slots(p).get('stone_pickaxe',0)>0,170,ident='g2')
    run('gregor',p,'Gregor, v skrinji tukaj zraven je zlato. Vzemi ga ven in mi ga daj.',lambda:slots(p).get('gold_ingot',0)>=5,60,c,ident='g3')
    run('gregor',p,'Gregor, zdaj pa pospravi ves svoj kruh in meso v to skrinjo.',lambda:bool(ask(f'testforblock {X+4} {y} {Z+3} chest -1 {{Items:[{{id:"minecraft:cooked_beef"}}]}}',r'(Successfully found)|has the data|does not|is Chest|had the data').group(1)),60,ident='g4')
    run('gregor',p,'Gregor, iz lesa in premoga, ki ga najdeš, mi naredi leseno skrinjo in jo postavi tukaj zraven.',lambda:many(p,'chest',8)-BASE['chest']>0,120,lambda:zero2(p,'chest',8),ident='g6')
    run('gregor',p,'Gregor, temno bo. Postavi štiri bakle okoli mene.',lambda:many(p,'torch')-BASE['torch']>=4,70,lambda:(zero(p,'torch'),send('rwdiag player Gregor own minecraft:torch 8')),ident='g5')
def M():
    n,p='Marija','Bor';X,Z=KRAJ[1];y=site(n,'marija',p,X,Z)
    run('marija',p,'Marija, ubij kravo in mi prinesi meso.',lambda:slots(p).get('beef',0)>0,90,lambda:send(f'summon cow {X+9} {ground(X+9,Z)} {Z}',f'summon cow {X+10} {ground(X+10,Z+2)} {Z+2}'),ident='m1')
    run('marija',p,'Marija, zajahaj tistega konja.',lambda:bool(ask(f'rwdiag player Marija state',r'RWTEST state.*riding=([a-z:_A-Z]+)').group(1)!='none'),50,lambda:send(f'summon horse {X+6} {ground(X+6,Z+4)} {Z+4} {{Tame:1b,SaddleItem:{{id:"minecraft:saddle",Count:1b,Damage:0s}}}}'),ident='m2')
    run('marija',p,'Marija, razjahaj.',lambda:ask(f'rwdiag player Marija state',r'RWTEST state.*riding=([a-z:_A-Z]+)').group(1)=='none',30,ident='m3')
    run('marija',p,'Marija, naredi mi majhno njivo in posadi pšenico. Semena in motiko imaš v torbi.',lambda:many(p,'wheat')>=6,100,lambda:send('rwdiag player Marija own minecraft:wheat_seeds 16','rwdiag player Marija own minecraft:iron_hoe 1'),ident='m4')
    run('marija',p,'Marija, tukaj zraven mi sama postavi kamnit zid, pet blokov dolg in dva visok. Kamen imaš.',lambda:many(p,'cobblestone')-BASE['cobblestone']>=10,110,lambda:(zero(p,'cobblestone'),send('rwdiag player Marija own minecraft:cobblestone 32')),ident='m5')
def S():
    n,p='Senca','Cene';X,Z=KRAJ[2];y=site(n,'senca',p,X,Z)
    run('senca',p,'Senca, ubij vse zombije okoli mene.',lambda:count('@e[type=husk]')==0,70,lambda:[send(f'summon husk {X+dx} {ground(X+dx,Z+dz)} {Z+dz}') for dx,dz in((9,3),(-8,5),(3,-10))],ident='s1')
    run('senca',p,'Senca, izkoplji mi tukaj zraven jamo, tri krat tri in dva globoko.',lambda:pit(p)-BASE['pit']>=16,120,lambda:BASE.update(pit=pit(p)),ident='s2')
    run('senca',p,'Senca, kaj držim v roki in koliko ovac vidiš tukaj?',lambda:'golden_axe'[:3]and False,14,lambda:send(f'rwdiag player {p} hold minecraft:golden_axe',*[f'summon sheep {X+5+i} {ground(X+5+i,Z-4)} {Z-4}' for i in range(3)]),ident='s3',settle=1)
    run('senca',p,'Senca, ulezi se v tisto posteljo in zaspi.',lambda:'asleep=true' in ask('rwdiag player Senca state',r'RWTEST state.*').group(0),50,lambda:send(f'setblock {X-4} {y} {Z+2} bed 0',f'setblock {X-4} {y} {Z+3} bed 8','time set 14000'),ident='s4')
    run('senca',p,'Senca, vstani. Pojdi do ovac, ostriži eno in mi prinesi volno.',lambda:any('wool' in k for k in slots(p)),70,lambda:send('time set 3000','rwdiag player Senca own minecraft:shears 1'),ident='s5')
send('gamerule doMobSpawning false','gamerule doDaylightCycle false','time set 3000','weather clear 100000');time.sleep(2)
def G2():
    n,p='Gregor','Ana';X,Z=KRAJ[0];X+=24;y=site(n,'gregor',p,X,Z)
    run('gregor',p,'Gregor, iz te železove rude mi naredi železen meč in mi ga prinesi.',lambda:slots(p).get('iron_sword',0)>0,150,lambda:send('rwdiag player Gregor own minecraft:iron_ore 2','rwdiag player Gregor own minecraft:coal 2','rwdiag player Gregor own minecraft:cobblestone 12'),ident='h1')
    run('gregor',p,'Gregor, tukaj zraven postavi kamnit steber, visok sedem blokov, in na vrh daj baklo.',lambda:many(p,'cobblestone',12)-BASE['cobblestone']>=7 and many(p,'torch',12)-BASE['torch']>=1,110,lambda:(zero2(p,'cobblestone',12),zero2(p,'torch',12),send('rwdiag player Gregor own minecraft:cobblestone 30','rwdiag player Gregor own minecraft:torch 2')),ident='h2')
    run('gregor',p,'Gregor, ta steber zdaj podri, prosim.',lambda:many(p,'cobblestone',12)-BASE['cobblestone']<=0 and time.time()-J3[0]>3,130,lambda:J3.__setitem__(0,time.time()),ident='h3')
def M2():
    n,p='Marija','Bor';X,Z=KRAJ[1];X+=0;y=site(n,'marija',p,X,Z)
    f=lambda:(send(*[f'setblock {X+4+i} {ground(X+4+i,Z+4+j)-1} {Z+4+j} farmland 7' for i in range(4) for j in range(3)]),send(*[f'setblock {X+4+i} {ground(X+4+i,Z+4+j)} {Z+4+j} wheat 7' for i in range(4) for j in range(3)]))
    run('marija',p,'Marija, požanji žito tukaj, speci iz njega kruh in mi ga prinesi.',lambda:slots(p).get('bread',0)>=3,110,f,ident='i1')
    run('marija',p,'Marija, pomolzi kravo in mi prinesi mleko. Vedro imaš.',lambda:slots(p).get('milk_bucket',0)>0,60,lambda:send(f'summon cow {X+7} {ground(X+7,Z-3)} {Z-3}','rwdiag player Marija own minecraft:bucket 1'),ident='i2')
    run('marija',p,'Marija, odpri tista vrata in mi povej, kaj je v skrinji za njimi.',lambda:bool(ask(f'testforblock {X-6} {y} {Z} wooden_door 4',r'(Successfully found)|The block at|is \w').group(1)),45,lambda:send(*[f'fill {X-10} {y} {Z-2} {X-6} {y+3} {Z+2} planks 0 hollow',f'setblock {X-6} {y+1} {Z} wooden_door 8',f'setblock {X-6} {y} {Z} wooden_door 0',f'setblock {X-6} {y+1} {Z} wooden_door 8',f'setblock {X-9} {y} {Z} chest 0 replace {{Items:[{{Slot:0b,id:"minecraft:diamond",Count:3b,Damage:0s}}]}}']),ident='i3',settle=14)
def S2():
    n,p='Senca','Cene';X,Z=KRAJ[2];X+=0;y=site(n,'senca',p,X,Z)
    d=lambda:run2()
    run('senca',p,'Senca, naberi mi dvajset kosov kamna. Kramp imaš.',lambda:slots(p).get('cobblestone',0)>=20,170,lambda:(send('rwdiag player Senca own minecraft:iron_pickaxe 1'),threading.Timer(12,lambda:send(f'rwdiag player {p} say Senca, kaj pa zdaj delaš?')).start()),ident='j1')
    run('senca',p,'Senca, hodi z mano in me varuj.',lambda:time.time()-J[0]>16 and count('@e[type=husk]')==0 and 'sledim' in ask('rwdiag player Senca state',r'RWTEST state.*').group(0),70,lambda:J.append(J.clear() or time.time()) or threading.Timer(9,lambda:send(f'rwdiag player {p} go {X+30} {Z}',*[f'summon husk {X+22+i} {ground(X+22+i,Z+3)} {Z+3}' for i in range(4)])).start(),ident='j2')
J=[0];J3=[0]
DEL='del=2' in sys.argv
KRAJ=[(512,128),(64,-128),(0,-320)] # svet s semenom rework27; land(3) najde nova
T=[threading.Thread(target=f) for f in((G2,M2,S2) if DEL else (G,M,S))];[t.start() for t in T];[t.join() for t in T]
print('\nIZID',sum(o for _,o,_ in out),'/',len(out),' '.join(f'{i}:{"+" if o else "-"}{d:.0f}' for i,o,d in sorted(out)))
