"""stolpi.py <world>: once the camp is founded, its general also keeps the land round the towers awake."""
import json,sys,shutil,os
V=sys.argv[1]+'/customnpcs/villages/'; u=json.load(open(V+'wolfgard.state.json',encoding='utf8'))['officers']['halvdan']
for n in ('wolfgard_south_tower','wolfgard_east_tower'):
    shutil.copy(os.path.dirname(os.path.abspath(__file__))+'/vas/villages/'+n+'.json',V); json.dump({'stage':8,'step':0,'council':0,'evening':0,'officers':{'halvdan':u}},open(V+n+'.state.json','w'))
print(u)
