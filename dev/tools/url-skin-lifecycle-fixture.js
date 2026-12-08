// M12.4 functional fixture; independent of all frozen cost scenarios.
const fs=require('fs'),path=require('path'),http=require('http'),zlib=require('zlib'),crypto=require('crypto');
const dir=process.argv[2];fs.mkdirSync(dir,{recursive:true});
const log=row=>fs.appendFileSync(path.join(dir,'http.jsonl'),JSON.stringify({...row,time:Date.now()})+'\n');
function crc(b){let c=0xffffffff;for(const v of b){c^=v;for(let i=0;i<8;i++)c=(c>>>1)^((c&1)?0xedb88320:0);}return(c^0xffffffff)>>>0;}
function chunk(name,b){const t=Buffer.from(name),n=Buffer.alloc(4),c=Buffer.alloc(4);n.writeUInt32BE(b.length);c.writeUInt32BE(crc(Buffer.concat([t,b])));return Buffer.concat([n,t,b,c]);}
function png(w,alternate){
 const h=w,head=Buffer.alloc(13),raw=Buffer.alloc(h*(1+w*4));head.writeUInt32BE(w);head.writeUInt32BE(h,4);head[8]=8;head[9]=6;
 for(let y=0;y<h;y++)for(let x=0;x<w;x++){const i=y*(1+w*4)+1+x*4,stripe=((x>>2)+(y>>2))&1;
  raw[i]=alternate?220:(stripe?20:70);raw[i+1]=alternate?(stripe?40:90):210;raw[i+2]=stripe?220:70;raw[i+3]=(x+y)%5===0?119:255;}
 return Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',head),chunk('IDAT',zlib.deflateSync(raw)),chunk('IEND',Buffer.alloc(0))]);
}
const images={},manifest={};for(const size of ['small','max'])for(const alternate of [false,true]){
 const key=size+(alternate?'-alternate':'');const b=png(size==='max'?2048:64,alternate);images[key]=b;
 fs.writeFileSync(path.join(dir,key+'.png'),b);manifest[key]={bytes:b.length,sha256:crypto.createHash('sha256').update(b).digest('hex')};
}
fs.writeFileSync(path.join(dir,'manifest.json'),JSON.stringify(manifest,null,2));
let active=0,seq=0;const counts=new Map(),sockets=new Set(),timers=new Set();
const server=http.createServer((req,res)=>{
 const id=++seq,mode=req.url.split('/')[2],count=(counts.get(req.url)||0)+1;counts.set(req.url,count);
 active++;log({event:'start',id,url:req.url,count,active});res.on('close',()=>{active--;log({event:'end',id,url:req.url,count,active});});
 if(mode==='hold'){res.writeHead(200,{'Content-Type':'image/png','Content-Length':images.small.length});res.flushHeaders();return;}
 if(!['max','small'].includes(mode)){res.writeHead(404);res.end();return;}
 // Small URL 2 is recreated once per cycle; every three requests start a
 // fresh initial/reload/recreate sequence. The others have only initial/reload.
 const period=req.url==='/cycles/small/2.png'?3:2;
 const alternate=(count-1)%period===1,key=mode+(alternate?'-alternate':'');
 const t=setTimeout(()=>{timers.delete(t);if(res.destroyed)return;const b=images[key];
  res.writeHead(200,{'Content-Type':'image/png','Content-Length':b.length,'Cache-Control':'no-store'});res.end(b);log({event:'sent',id,url:req.url,count,key});
 },100);timers.add(t);
});
server.on('connection',s=>{sockets.add(s);s.on('close',()=>sockets.delete(s));});
server.listen(0,'127.0.0.1',()=>fs.writeFileSync(path.join(dir,'ready.json'),JSON.stringify({port:server.address().port})));
const stop=setInterval(()=>{if(!fs.existsSync(path.join(dir,'stop')))return;clearInterval(stop);for(const t of timers)clearTimeout(t);for(const s of sockets)s.destroy();server.close(()=>log({event:'stopped',active}));},100);
