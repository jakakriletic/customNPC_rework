// node fps.js [RwBattle ...=1 0]: ista bitka 500 proti 500 (prizor 'meri') v kopiji lastnikovega klienta, za vsako vrednost stikala en zagon s svezim svetom.
const cp=require('child_process'),fs=require('fs'),path=require('path');const B=path.resolve(__dirname,'../..'),K=path.resolve(B,'../m19-klient');
for(const v of process.argv.slice(2).length?process.argv.slice(2):['1','0']){
  fs.rmSync(K+'/saves/QA Bitka',{recursive:true,force:true});fs.cpSync(B+'/dev/run-qa/saves/QA Bitka',K+'/saves/QA Bitka',{recursive:true});
  cp.execFileSync(process.execPath,[B+'/tools/qa/sovrazni-frakciji.mjs',K+'/saves/QA Bitka/customnpcs/factions.dat','barve']);
  cp.execFileSync(process.execPath,[B+'/tools/qa/spopad.mjs','500','64','meri','0','96','epic']);
  fs.writeFileSync(K+'/qa/ukazi.txt','!load QA Bitka\n!wait 400\n'+fs.readFileSync(B+'/tools/qa/spopad.txt','utf8')+'!quit\n');fs.rmSync(K+'/qa/izhod.txt',{force:true});
  const c=K+'/config/CustomNpcs.cfg';fs.writeFileSync(c,fs.readFileSync(c,'utf8').replace(/^RwBattle=\d/m,'RwBattle='+v));
  cp.spawnSync(process.execPath,[__dirname+'/klient.js','m19-klient','400000'],{stdio:'inherit'});
  console.log('== RwBattle='+v);const o=fs.readFileSync(K+'/qa/izhod.txt','utf8').split('\n');
  for(const l of o.filter(l=>/MEASURE|measure|RWBATTLE|FPS|pripravljeno|konec/i.test(l)))console.log(l.slice(0,300));
}
