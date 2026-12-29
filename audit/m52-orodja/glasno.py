# glasno.py <server>: the same script, but every blow, word and mistake goes to the log (only for the test copy)
import json,sys,re
p=sys.argv[1]+'/customnpcs/rigs/gorgon.rig.json';d=json.load(open(p,encoding='utf8'));s='\n'.join(d['script'])
L="java.lang.System.out.println('GORGON ' + me.getWorld().getTotalTime() + ' ' + "
s=s.replace("    last = clip; turnTo = t;","    last = clip; turnTo = t; "+L+"'STRIKE ' + clip + ' -> ' + t.getName() + ' hp ' + t.getHealth() + ' d ' + distance(t).toFixed(1));")
s=s.replace("function play(clip) {","function play(clip) { "+L+"'PLAY ' + clip + ' hunger ' + hunger + ' rage ' + rage.toFixed(0));")
s=s.replace("    pup.say(l[","    "+L+"'BARK ' + what);\n    pup.say(l[")
s=s.replace("    mode = m;","    mode = m; "+L+"'MODE ' + m);",1)
s=s.replace("        if (fitting) {","        "+L+"'CRUSH ' + h.getName() + ' fit ' + fitting + ' y ' + (h.getY() - me.getY()).toFixed(2));\n        if (fitting) {")
s=s.replace("    var temper = pup.temper(),","    if (now % 200 < 10) { "+L+"'STATE low ' + low.length + ' pigs ' + pigs.length + ' rage ' + rage.toFixed(1) + ' hunger ' + hunger + ' free ' + free() + ' how ' + pup.how() + ' temper ' + pup.temper() + ' anim ' + raw().currentAnimation + ' ' + pup.status()); }\n    var temper = pup.temper(),")
s=s.replace("    if (own(t)) { if","    if (own(t)) { "+L+"'OWN ' + t.getName()); if")
s=s.replace("    lead(true);\n    ready =","    "+L+"'FACTION ' + me.getFaction().getId() + ' ' + (t.getType() == 2 ? t.getFaction().getId() : t.getType()));\n    lead(true);\n    ready =")
for f in ('timer','tick','init','animationEvent','kill','damaged','died'):
    s=s.replace(f"function {f}(e) {{",f"function {f}(e) {{ try {{ {f}_(e); }} catch (x) {{ java.lang.System.out.println('GORGON ERROR {f} ' + x + ' ' + (x.lineNumber || '')); }} }}\nfunction {f}_(e) {{",1)
s=s.replace("var RAGE_EVERY = 6 * 60 * 20;","var RAGE_EVERY = 400;").replace("nextFit = now + 1200","nextFit = now + 100")
d['script']=s.split('\n');json.dump(d,open(p,'w',encoding='utf8'),ensure_ascii=False)
