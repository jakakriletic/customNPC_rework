// node reci.js <name> <words> ... : the artificial voice says it into <name>.wav, 16 kHz
const fs=require('fs'),path=require('path'),{spawnSync}=require('child_process');const V='C:/Users/jakak/Desktop/customNPC_rework/.overnight/m27-glas/voice/',O=__dirname+'/';
const find=(d,n)=>{for(const f of fs.readdirSync(d,{withFileTypes:true})){const p=d+'/'+f.name;if(f.isDirectory()){const r=find(p,n);if(r)return r}else if(f.name===n)return p}};const exe=find(V,'piper.exe');
const a=process.argv.slice(2),names=a.filter((_,i)=>i%2===0),S=a.filter((_,i)=>i%2);
const p=spawnSync(exe,['--model',V+'sl_SI-artur-medium.onnx','--output_dir',O+'t','--quiet'],{cwd:path.dirname(exe),input:S.join('\n')+'\n',encoding:'utf8'});
p.stdout.split(/\r?\n/).filter(Boolean).forEach((f,i)=>{spawnSync('ffmpeg',['-v','error','-y','-i',f,'-ar','16000','-ac','1',O+names[i]+'.wav']);fs.rmSync(f)});console.log(names.length,'said');
