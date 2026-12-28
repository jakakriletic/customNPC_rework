import sys
p='../m27-streznik/server.properties';d=dict(l.rstrip('\n').split('=',1) for l in open('../m36-orodja/server.properties.prej') if '=' in l)
d.update({'level-name':'svet-bitka','level-type':'CUSTOMIZED','level-seed':sys.argv[1],'generator-settings':'{"fixedBiome":1,"useVillages":false,"useStrongholds":false,"useMineShafts":false,"useTemples":false,"useMonuments":false,"useMansions":false,"useDungeons":false,"useWaterLakes":false,"useLavaLakes":false,"useCaves":false,"useRavines":false}','generate-structures':'false','spawn-monsters':'false','spawn-animals':'false','difficulty':'2','gamemode':'1','enable-command-block':'true','max-tick-time':'-1','spawn-protection':'0'})
open(p,'w').write(''.join(f'{k}={v}\n' for k,v in d.items()))
