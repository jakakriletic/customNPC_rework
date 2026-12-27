# Umetni vzorec glasu: Kokoro prebere bojni govor. python -I vzorec.py <voice|mix a+b> <speed> <izhod.wav>
import sys,os;D=os.path.dirname(os.path.abspath(__file__));sys.path.insert(0,os.path.join(D,'lib'))
import ctypes,json,re,wave,numpy as np,onnxruntime as ort
P=r'C:\Users\jakak\Desktop\Servers\novadvantura\customnpcs\voice\piper'
os.add_dll_directory(P);e=ctypes.CDLL(os.path.join(P,'espeak-ng.dll'));e.espeak_TextToPhonemes.restype=ctypes.c_char_p;e.espeak_TextToPhonemes.argtypes=[ctypes.POINTER(ctypes.c_char_p),ctypes.c_int,ctypes.c_int]
e.espeak_Initialize(2,0,(P+r'\espeak-ng-data').encode(),0);e.espeak_SetVoiceByName(b'en')
def ph(t):
    out=''
    for part in re.findall(r'[^,.!?;:]+|[,.!?;:]',t):
        if part in ',.!?;:': out=out.rstrip()+part+' ';continue
        p=ctypes.c_char_p(part.encode())
        while p.value: out+=e.espeak_TextToPhonemes(ctypes.byref(p),1,2).decode()+' '
    return out.strip()
V=json.load(open(D+'/kokoro/tokenizer.json',encoding='utf8'))['model']['vocab']
s=ort.InferenceSession(D+'/kokoro/model_fp16.onnx',providers=['CPUExecutionProvider'])
def govor(t,v,speed):
    ids=[V[c] for c in ph(t) if c in V][:508]
    st=sum(np.fromfile(D+f'/kokoro/{n}.bin',dtype=np.float32).reshape(-1,1,256)[len(ids)] for n in v.split('+'))/len(v.split('+'))
    return s.run(None,{'input_ids':[[0]+ids+[0]],'style':st.astype(np.float32),'speed':np.array([speed],np.float32)})[0].squeeze()
T="Listen to me, brothers! We stood at the gates when the North burned, and we did not kneel. They took our king, they took our walls. But they never took us! So lift your heads, sharpen your blades, and follow me into the dark."
if __name__=='__main__':
    a=govor(T,sys.argv[1],float(sys.argv[2]));w=wave.open(sys.argv[3],'wb');w.setparams((1,2,24000,0,'','' if 0 else 'NONE'))if 0 else None
    w.setnchannels(1);w.setsampwidth(2);w.setframerate(24000);w.writeframes((np.clip(a/max(1e-6,abs(a).max())*.9,-1,1)*32767).astype('<i2').tobytes());w.close();print(sys.argv[1],round(len(a)/24000,1),'s')
