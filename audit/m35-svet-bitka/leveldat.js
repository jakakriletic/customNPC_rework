// leveldat.js <world> <x> <y> <z> "<name>": opens in the client with commands, creative; the player stands at his post with the staff in his hand
const fs=require('fs'),z=require('zlib'),[,,W,X,Y,Z,NAME]=process.argv,f=W+'/level.dat';let b=z.gunzipSync(fs.readFileSync(f));
const key=(t,n)=>Buffer.concat([Buffer.from([t,0,Buffer.byteLength(n)]),Buffer.from(n)]);
const at=(t,n)=>{const i=b.indexOf(key(t,n));if(i<0)throw n;return i+3+n.length;};
b[at(1,'allowCommands')]=1;b.writeInt32BE(1,at(3,'GameType'));
{const i=at(8,'LevelName'),l=b.readUInt16BE(i),n=Buffer.from(NAME),h=Buffer.alloc(2);h.writeUInt16BE(n.length);b=Buffer.concat([b.slice(0,i),h,n,b.slice(i+2+l)]);}
if(b.indexOf(key(10,'Player'))>=0)throw 'Player exists';
const D=v=>{const q=Buffer.alloc(8);q.writeDoubleBE(v);return q;},F=v=>{const q=Buffer.alloc(4);q.writeFloatBE(v);return q;},I=v=>{const q=Buffer.alloc(4);q.writeInt32BE(v);return q;},S=s=>{const q=Buffer.alloc(2);q.writeUInt16BE(s.length);return Buffer.concat([q,Buffer.from(s)]);};
const list=(n,t,a)=>Buffer.concat([key(9,n),Buffer.from([t]),I(a.length),...a]);
const item=(s,id,c)=>Buffer.concat([key(1,'Slot'),Buffer.from([s]),key(8,'id'),S(id),key(1,'Count'),Buffer.from([c]),key(2,'Damage'),Buffer.from([0,0]),Buffer.from([0])]);
const P=Buffer.concat([key(10,'Player'),list('Pos',6,[D(+X),D(+Y),D(+Z)]),list('Rotation',5,[F(-115),F(12)]),list('Motion',6,[D(0),D(0),D(0)]),key(3,'playerGameType'),I(1),key(3,'Dimension'),I(0),key(5,'Health'),F(20),key(3,'foodLevel'),I(20),key(1,'OnGround'),Buffer.from([1]),
 list('Inventory',10,[item(0,'customnpcs:general_staff',1),item(1,'customnpcs:npcwand',1),item(2,'customnpcs:npcmobcloner',1),item(3,'minecraft:diamond_sword',1)]),Buffer.from([0])]);
const d=at(10,'Data');b=Buffer.concat([b.slice(0,d),P,b.slice(d)]);fs.writeFileSync(f,z.gzipSync(b));console.log('ok');
