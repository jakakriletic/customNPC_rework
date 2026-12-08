'use strict';
// M12.3 disk cache proof only; independent of the frozen M12.1/M12.2 fixtures.
// The phase file (A, B, B-reload, C) selects the origin behaviour; every
// response is logged with its conditional request headers.
const fs = require('fs'), path = require('path'), http = require('http'), zlib = require('zlib'), crypto = require('crypto');
const dir = process.argv[2];
fs.mkdirSync(dir, {recursive:true});
const log = row => fs.appendFileSync(path.join(dir, 'http.jsonl'), JSON.stringify({...row,time:Date.now()})+'\n');
function crc(b) { let c=0xffffffff; for (const v of b) { c^=v; for(let i=0;i<8;i++) c=(c>>>1)^((c&1)?0xedb88320:0); } return (c^0xffffffff)>>>0; }
function chunk(name,b) { const t=Buffer.from(name), n=Buffer.alloc(4), c=Buffer.alloc(4); n.writeUInt32BE(b.length); c.writeUInt32BE(crc(Buffer.concat([t,b]))); return Buffer.concat([n,t,b,c]); }
function png(alternate) {
    const w=64,h=64, head=Buffer.alloc(13), raw=Buffer.alloc(h*(1+w*4));
    head.writeUInt32BE(w);head.writeUInt32BE(h,4);head[8]=8;head[9]=6;
    for(let y=0;y<h;y++) for(let x=0;x<w;x++) {
        const i=y*(1+w*4)+1+x*4, stripe=((x>>2)+(y>>2))&1;
        raw[i]=alternate?220:(stripe?20:70);raw[i+1]=alternate?(stripe?40:90):210;raw[i+2]=stripe?220:70;raw[i+3]=255;
    }
    return Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',head),chunk('IDAT',zlib.deflateSync(raw)),chunk('IEND',Buffer.alloc(0))]);
}
const images={normal:png(false),alternate:png(true)}, manifest={};
for(const [key,b] of Object.entries(images)) { fs.writeFileSync(path.join(dir,key+'.png'),b);manifest[key]={bytes:b.length,sha256:crypto.createHash('sha256').update(b).digest('hex')}; }
fs.writeFileSync(path.join(dir,'manifest.json'),JSON.stringify(manifest,null,2));
const MODIFIED='Tue, 01 Dec 2026 10:00:00 GMT';
// Origin behaviour per mode. Run A and C: everything 200. Run B/B-reload: the
// changed resource has a new ETag/image, gone is 404 and flaky answers 503.
function origin(mode, second) {
    switch(mode) {
        case 'fresh': return {cc:'public, max-age=3600', etag:'"f1"'};
        case 'nocache': return {cc:'no-cache', etag:'"n1"'};
        case 'expired': return {cc:'max-age=0', modified:MODIFIED};
        case 'nostore': return {cc:'no-store'};
        case 'changed': return second ? {cc:'max-age=0', etag:'"c2"', image:'alternate'} : {cc:'max-age=0', etag:'"c1"'};
        case 'corrupt': return {cc:'public, max-age=3600', etag:'"x1"'};
        case 'gone': return second ? {status:404} : {cc:'max-age=0', etag:'"g1"'};
        case 'flaky': return second ? {status:503} : {cc:'max-age=0', etag:'"s1"'};
        default: return {status:404};
    }
}
const sockets=new Set();let active=0,seq=0;
const server=http.createServer((req,res)=>{
    const id=++seq, mode=(req.url.match(/^\/cache\/([a-z]+)\.png$/)||[])[1];
    let phase='A'; try { phase=fs.readFileSync(path.join(dir,'phase'),'utf8').trim(); } catch(e) { }
    active++;log({event:'start',id,url:req.url,phase,active});
    res.on('close',()=>{active--;log({event:'end',id,url:req.url,phase,active});});
    const o=origin(mode, phase.startsWith('B')), inm=req.headers['if-none-match']||'', ims=req.headers['if-modified-since']||'';
    let status=o.status||200, body=status===200?images[o.image||'normal']:Buffer.from('x');
    if(!o.status&&((o.etag&&inm===o.etag)||(o.modified&&ims===o.modified))) { status=304; body=Buffer.alloc(0); }
    const headers={'Content-Type':'image/png'};
    if(o.cc) headers['Cache-Control']=o.cc;
    if(o.etag) headers['ETag']=o.etag;
    if(o.modified) headers['Last-Modified']=o.modified;
    if(status!==304) headers['Content-Length']=body.length;
    res.writeHead(status,headers);res.end(status===304?undefined:body);
    log({event:'response',id,url:req.url,phase,status,inm,ims,bytes:status===304?0:body.length,image:status===200?(o.image||'normal'):''});
});
server.on('connection',s=>{sockets.add(s);s.on('close',()=>sockets.delete(s));});
server.listen(0,'127.0.0.1',()=>fs.writeFileSync(path.join(dir,'ready.json'),JSON.stringify({port:server.address().port})));
const stop=setInterval(()=>{
    if(!fs.existsSync(path.join(dir,'stop')))return;
    clearInterval(stop);for(const s of sockets)s.destroy();
    server.close(()=>log({event:'stopped',active}));
},100);
