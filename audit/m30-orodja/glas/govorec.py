# M30: a voice with feelings for the characters of CustomNPCs Rework (Chatterbox Turbo, ONNX, any DirectX 12 card).
# A line "<voice>\t<text>" comes in, the path of a wav goes out; an empty line when it did not work. Voices are <voice>.wav beside this file.
import os,sys;D=os.path.dirname(os.path.abspath(__file__));sys.path.insert(0,os.path.join(D,'lib'))
import re,time,wave,tempfile,uuid,numpy as np,onnxruntime as ort
from tokenizers import Tokenizer
ort.set_default_logger_severity(3)
M=os.path.join(D,'model');START,STOP,SILENCE=6561,6562,4299
def log(*a): print(*a,file=sys.stderr,flush=True)
GPU='DmlExecutionProvider' in ort.get_available_providers() and '--cpu' not in sys.argv
def session(n,gpu=True,kind='_fp16'):
    o=ort.SessionOptions();o.intra_op_num_threads=2
    if gpu and GPU: o.enable_mem_pattern=False;o.execution_mode=ort.ExecutionMode.ORT_SEQUENTIAL
    return ort.InferenceSession(os.path.join(M,n+kind+'.onnx'),o,providers=(['DmlExecutionProvider'] if gpu and GPU else [])+['CPUExecutionProvider'])
def read(p):
    w=wave.open(p,'rb');a=np.frombuffer(w.readframes(w.getnframes()),'<i2').astype(np.float32)/32768;r=w.getframerate();a=a.reshape(-1,w.getnchannels()).mean(1);w.close()
    return a if r==24000 else np.interp(np.arange(int(len(a)*24000/r))*r/24000,np.arange(len(a)),a).astype(np.float32)
KNOWN={}
def person(v):
    """What the model has to know of a voice; reckoned once, then kept in a file."""
    if v in KNOWN: return KNOWN[v]
    w,z=os.path.join(D,v+'.wav'),os.path.join(D,v+'.npz')
    if not os.path.exists(z) or os.path.exists(w) and os.path.getmtime(w)>os.path.getmtime(z):
        s=session('speech_encoder',False);r=s.run(None,{'audio_values':read(w)[None]});np.savez(z,*r);del s
    q=np.load(z);KNOWN[v]=[q['arr_%d'%i] for i in range(4)];return KNOWN[v]
TOK=Tokenizer.from_file(os.path.join(M,'tokenizer.json')).compile();EMB=session('embed_tokens',False);LM=session('language_model',False,'_q4h');DEC=session('conditional_decoder')
PAST=[i for i in LM.get_inputs() if 'past_key' in i.name];OUT=[o.name for o in LM.get_outputs()];F=np.float16 if 'float16' in PAST[0].type else np.float32;E=next(i for i in LM.get_inputs() if i.name=='inputs_embeds')
EF=np.float16 if 'float16' in E.type else np.float32
RNG=np.random.default_rng()
def pick(l,seen,temp,k=1000,p=0.95,penalty=1.2):
    l=l.astype(np.float32).copy();u=np.unique(seen);l[u]=np.where(l[u]<0,l[u]*penalty,l[u]/penalty);l/=temp
    i=np.argpartition(l,-k)[-k:];i=i[np.argsort(-l[i])];q=np.exp(l[i]-l[i[0]]);q/=q.sum();c=np.cumsum(q);n=int(np.searchsorted(c,p))+1;q=q[:n]/q[:n].sum()
    return int(RNG.choice(i[:n],p=q))
START_OF={}
def step(x,past,n):
    """x are the new places, n how many there were before."""
    k=x.shape[1];r=LM.run(None,{'inputs_embeds':x,'attention_mask':np.ones((1,n+k),np.int64),'position_ids':np.arange(n,n+k,dtype=np.int64)[None],**{i.name:p for i,p in zip(PAST,past)}})
    return r[0][0,-1],r[1:],n+k
def speak(v,text,temp=0.6):
    cond,prompt,emb,feat=person(v)
    # The voice itself comes first and is the same every time.
    if v not in START_OF: START_OF[v]=step(cond.astype(EF),[np.zeros((1,16,0,64),F)]*len(PAST),0)[1:]
    past,n=START_OF[v];seen=[START]
    x=EMB.run(None,{'input_ids':np.array([TOK.encode(text).ids],np.int64)})[0].astype(EF)
    for _ in range(min(1000,60+len(text)*4)):
        l,past,n=step(x,past,n);t=pick(l,seen,temp)
        if t==STOP: break
        seen.append(t);x=EMB.run(None,{'input_ids':np.array([[t]],np.int64)})[0].astype(EF)
    s=[t for t in seen[1:] if t<START]
    a=DEC.run(None,{'speech_tokens':np.concatenate([prompt,np.array([s+[SILENCE]*3],np.int64)],1),'speaker_embeddings':emb,'speaker_features':feat})[0].squeeze().astype(np.float32)
    return a/max(0.05,np.abs(a).max())*0.92,len(s)
def save(a,p):
    w=wave.open(p,'wb');w.setnchannels(1);w.setsampwidth(2);w.setframerate(24000);w.writeframes((np.clip(a,-1,1)*32767).astype('<i2').tobytes());w.close();return p
def main():
    T=os.path.join(tempfile.gettempdir(),'rwsoul');os.makedirs(T,exist_ok=True)
    # Everybody known beforehand, and the card warmed up: the first sentence shall not wait.
    for f in sorted({f[:-4] for f in os.listdir(D) if f.endswith(('.wav','.npz'))}):
        try: person(f);speak(f,'On your feet, lads.')
        except Exception as e: log('WRONG voice',f,repr(e))
    log('ready, '+('graphics card' if GPU else 'processor only'))
    for l in sys.stdin.buffer:
        try:
            v,text=l.decode('utf8').strip().split('\t',1);t=time.time();a,n=speak(re.sub(r'[^\w+-]','',v),text)
            log(f'{len(a)/24000:.1f}s in {time.time()-t:.2f}s, {n} tokens: {text[:60]}');print(save(a,os.path.join(T,uuid.uuid4().hex+'.wav')),flush=True)
        except Exception as e: log('WRONG',repr(e));print('',flush=True)
if __name__=='__main__': main()
