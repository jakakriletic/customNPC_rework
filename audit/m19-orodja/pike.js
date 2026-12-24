// node pike.js [moz na stran=500] [pik na stran=96]: koliko pikinirjev in zastavonos pozna klient in koliko streznik, ob vpisu v vojsko in v bitki.
const cp=require('child_process'),fs=require('fs'),path=require('path');const B=path.resolve(__dirname,'../..'),K=path.resolve(B,'../m19-klient');
fs.rmSync(K+'/saves/QA Bitka',{recursive:true,force:true});fs.cpSync(B+'/dev/run-qa/saves/QA Bitka',K+'/saves/QA Bitka',{recursive:true});
cp.execFileSync(process.execPath,[B+'/tools/qa/sovrazni-frakciji.mjs',K+'/saves/QA Bitka/customnpcs/factions.dat','barve']);
cp.execFileSync(process.execPath,[B+'/tools/qa/spopad.mjs',process.argv[2]||'500','64','brez','0',process.argv[3]||'96','epic']);
let s=fs.readFileSync(B+'/tools/qa/spopad.txt','utf8').replace('/rwarmy create rdeci','!pikes\n/rwarmy create rdeci').replace('!echo pripravljeno','!pikes\n!wait 40\n!pikes\n!echo pripravljeno').replace('!echo konec','!tp\n!wait 100\n!pikes\n!shot pike-1\n!wait 100\n!pikes\n!shot pike-2\n!wait 10\n!echo konec').replace('!tp','/tp @p -215 115 446 180 18');
fs.writeFileSync(K+'/qa/ukazi.txt','!load QA Bitka\n!wait 400\n'+s+'!quit\n');fs.rmSync(K+'/qa/izhod.txt',{force:true});
const c=K+'/config/CustomNpcs.cfg';fs.writeFileSync(c,fs.readFileSync(c,'utf8').replace(/^RwBattle=\d/m,'RwBattle=1'));
cp.spawnSync(process.execPath,[__dirname+'/klient.js','m19-klient','400000'],{stdio:'inherit'});
for(const l of fs.readFileSync(K+'/qa/izhod.txt','utf8').split('\n').filter(l=>/PIKES|RUN.*rwarmy|assigned|pripravljeno|konec|ERR/.test(l)))console.log(l.slice(0,220));
