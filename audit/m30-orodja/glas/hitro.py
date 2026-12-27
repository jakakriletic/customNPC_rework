# language_model_q4.onnx -> language_model_q4h.onnx: MatMulNBits with accuracy_level 4 (int8 kernels). Plain protobuf by hand, no onnx package.
import sys
def vi(b,i):
    r=s=0
    while 1:
        c=b[i];i+=1;r|=(c&127)<<s;s+=7
        if c<128:return r,i
def ev(n):
    o=b''
    while n>127:o+=bytes([n&127|128]);n>>=7
    return o+bytes([n])
def parts(b):
    i=0
    while i<len(b):
        a=i;k,i=vi(b,i);t=k&7
        if t==0:v,i=vi(b,i)
        elif t==2:n,i=vi(b,i);v=b[i:i+n];i+=n
        elif t==5:v=b[i:i+4];i+=4
        else:v=b[i:i+8];i+=8
        yield k>>3,t,v,b[a:i]
def ld(f,v):return ev(f<<3|2)+ev(len(v))+v
N=0
def node(b):
    global N
    p=list(parts(b))
    if not any(f==4 and v==b'MatMulNBits' for f,t,v,r in p):return b
    N+=1;o=b''.join(r for f,t,v,r in p if not(f==5 and any(g==1 and w==b'accuracy_level' for g,_,w,_ in parts(v))))
    return o+ld(5,ld(1,b'accuracy_level')+ev(3<<3)+ev(4)+ev(20<<3)+ev(2))
m=open(sys.argv[1],'rb').read()
out=b''.join(ld(7,b''.join(ld(1,node(v)) if f==1 else r for f,t,v,r in parts(g))) if f0==7 else r0 for f0,t0,g,r0 in parts(m))
open(sys.argv[2],'wb').write(out);print(N,'nodes')
