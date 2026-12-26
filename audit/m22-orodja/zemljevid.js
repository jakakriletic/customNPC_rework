// node zemljevid.js <folder in .overnight> [step=16]: reads the region files of the test world and draws land (#), beach (:), water (.) and unknown ( ), one character per <step> blocks;
// then lists islands: pieces of land of 60x60 to 400x400 blocks with sea all round. Coordinates are blocks.
const fs=require('fs'),z=require('zlib'),path=require('path'),R=path.join(__dirname,'..','..','.overnight',process.argv[2],'svet','region'),S=+(process.argv[3]||16);
function nbt(b){let p=0;const u8=()=>b[p++],i16=()=>(p+=2,b.readInt16BE(p-2)),i32=()=>(p+=4,b.readInt32BE(p-4)),str=()=>{const n=b.readUInt16BE(p);p+=2+n;return b.toString('utf8',p-n,p);};
 const v=t=>{switch(t){case 1:return u8();case 2:return i16();case 3:return i32();case 4:p+=8;return 0;case 5:p+=4;return 0;case 6:p+=8;return 0;case 7:{const n=i32();p+=n;return b.subarray(p-n,p);}case 8:return str();case 9:{const k=u8(),n=i32(),a=[];for(let i=0;i<n;i++)a.push(v(k));return a;}case 10:{const o={};for(let k;(k=u8());){const s=str();o[s]=v(k);}return o;}case 11:{const n=i32(),a=[];for(let i=0;i<n;i++)a.push(i32());return a;}case 12:{const n=i32();p+=8*n;return 0;}}throw t;};
 u8();str();return v(10);}
const cells=new Map();
for(const f of fs.readdirSync(R)){const b=fs.readFileSync(path.join(R,f));if(b.length<8192)continue;for(let i=0;i<1024;i++){const o=b.readUInt32BE(i*4)>>>8;if(!o||o*4096+5>b.length)continue;const n=b.readUInt32BE(o*4096);if(!n)continue;let c;try{c=nbt(z.inflateSync(b.subarray(o*4096+5,o*4096+4+n))).Level;}catch(e){continue;}
 if(!c.TerrainPopulated||c.xPos>100000)continue;const sec=c.Sections.find(s=>s.Y===3);if(!sec)continue;let w=0,m=0;for(let k=0;k<256;k+=5){const id=sec.Blocks[14*256+k];if(id===9||id===8)w++;m++;}
 cells.set(c.xPos+','+c.zPos,{w:w/m,h:Math.max(...c.HeightMap.filter((_,k)=>k%17===0)),b:c.Biomes[136]});}}
let x0=1e9,x1=-1e9,z0=1e9,z1=-1e9;for(const k of cells.keys()){const[x,y]=k.split(',').map(Number);x0=Math.min(x0,x);x1=Math.max(x1,x);z0=Math.min(z0,y);z1=Math.max(z1,y);}
console.log('chunks',cells.size,'x',x0*16,x1*16+15,'z',z0*16,z1*16+15);const T=S/16;
for(let cz=z0;cz<=z1;cz+=T){let l='';for(let cx=x0;cx<=x1;cx+=T){const c=cells.get(cx+','+cz);l+=!c?' ':c.w>0.9?'.':c.w>0.2?':':'#';}console.log(String(cz*16).padStart(6),l);}
const seen=new Set();for(const k of cells.keys()){if(seen.has(k)||cells.get(k).w>0.5)continue;const q=[k],l=[];seen.add(k);let edge=false;while(q.length){const c=q.pop();l.push(c);const[x,y]=c.split(',').map(Number);for(const[a,d]of[[1,0],[-1,0],[0,1],[0,-1]]){const n=(x+a)+','+(y+d),e=cells.get(n);if(!e){edge=true;continue;}if(!seen.has(n)&&e.w<=0.5){seen.add(n);q.push(n);}}}
 const xs=l.map(c=>+c.split(',')[0]),zs=l.map(c=>+c.split(',')[1]);if(l.length>=6)console.log(edge?'mainland':'island',l.length,'chunks, x',Math.min(...xs)*16,Math.max(...xs)*16+15,'z',Math.min(...zs)*16,Math.max(...zs)*16+15,'top',Math.max(...l.map(c=>cells.get(c).h)));}
