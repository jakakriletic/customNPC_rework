// node beli.mjs rec.raw prefix pLo pHi step win(s) hop(s) max(s): matched filter on the whitened recording; score in sigma
import fs from 'fs';
const [,,rec,pre,lo,hi,st,win,hopS,maxS]=process.argv;const N=1<<17,SR=16000;
const co=new Float64Array(N/2),si=new Float64Array(N/2);for(let i=0;i<N/2;i++){co[i]=Math.cos(2*Math.PI*i/N);si[i]=Math.sin(2*Math.PI*i/N)}
const rev=new Uint32Array(N);for(let i=0;i<N;i++)rev[i]=(rev[i>>1]>>1)|((i&1)?N>>1:0);
function fft(re,im){for(let i=0;i<N;i++){const j=rev[i];if(i<j){let t=re[i];re[i]=re[j];re[j]=t;t=im[i];im[i]=im[j];im[j]=t}}
 for(let L=2;L<=N;L<<=1){const h=L>>1,s=N/L;for(let i=0;i<N;i+=L)for(let k=0,q=0;k<h;k++,q+=s){const c=co[q],d=-si[q],a=i+k,b=a+h,x=re[b]*c-im[b]*d,y=re[b]*d+im[b]*c;re[b]=re[a]-x;im[b]=im[a]-y;re[a]+=x;im[a]+=y}}}
const raw=f=>{const b=fs.readFileSync(f);return new Float32Array(b.buffer.slice(b.byteOffset,b.byteOffset+b.length))};
const R=raw(rec),A=new Float64Array(N),B=new Float64Array(N);A.set(R);fft(A,B);
const P=new Float64Array(N+1);for(let i=0;i<N;i++)P[i+1]=P[i]+A[i]*A[i]+B[i]*B[i];
const w=new Float64Array(N);for(let i=0;i<N;i++){const f=Math.min(i,N-i)*SR/N;if(f<250||f>6000)continue;const a=Math.max(0,i-150),b=Math.min(N,i+150);w[i]=1/((P[b]-P[a])/(b-a)+1e-9)}
const W=Math.round(win*SR),hop=Math.round(hopS*SR),out=[];
for(const f of fs.readdirSync('.').filter(f=>f.startsWith(pre)&&f.endsWith('.raw'))){const s=raw(f);const best=[];
 for(let p=+lo;p<=+hi+1e-9;p+=+st){const n=Math.floor(s.length/p)-1;for(let a=0;a<Math.min(n,maxS*SR);a+=hop){const L=Math.min(W,n-a);if(L<W*.4&&a>0)break;
  const re=new Float64Array(N),im=new Float64Array(N);for(let i=0;i<L;i++){const q=(a+i)*p,k=q|0;re[i]=s[k]+(q-k)*(s[k+1]-s[k])}
  fft(re,im);let e=0;for(let i=0;i<N;i++){e+=w[i]*(re[i]*re[i]+im[i]*im[i]);const x=(A[i]*re[i]+B[i]*im[i])*w[i],y=(B[i]*re[i]-A[i]*im[i])*w[i];re[i]=x;im[i]=-y}
  if(e<1e-12)continue;fft(re,im);let sq=0,m=0,at=0;const M=R.length;for(let i=0;i<M;i++){const c=re[i]*re[i];sq+=c;if(c>m){m=c;at=i}}
  best.push([Math.sqrt(m/(sq/M)),p,a/SR*p,at/SR])}}
 best.sort((x,y)=>y[0]-x[0]);if(best.length)out.push([best[0][0],`${rec.slice(0,6)} ${f.replace('.raw','')} | `+best.slice(0,4).map(b=>`${b[0].toFixed(1)}s p=${b[1].toFixed(4)} vzorec@${b[2].toFixed(2)} pos@${b[3].toFixed(2)}`).join(' | ')])}
out.sort((a,b)=>b[0]-a[0]);for(const o of out.slice(0,6))console.log(o[1]);
