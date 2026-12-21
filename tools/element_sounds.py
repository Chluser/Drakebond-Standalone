"""Generate the original mono spell cues. Dependencies: numpy, soundfile. No samples."""
from pathlib import Path
import numpy as np
import soundfile as sf

OUT = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/drakebond/sounds/skills'
OUT.mkdir(exist_ok=True,parents=True)
sets = [
    ('flame fang trail mantle meteor phoenix', [0,5,5,6,14,14], [83,98,124,73,55,110]),
    ('frost lance prison shell blizzard zero', [0,9,9,6,9,14], [330,523,392,262,294,220]),
    ('jet vortex wave cleanse dome depths', [0,6,9,6,6,9], [220,147,98,392,262,110]),
    ('roots spores grace guards thorns tree', [9,9,0,14,6,14], [147,294,330,110,196,220])
]
sr=44100
for school,(keys,delay,roots) in enumerate(sets):
    for k,key in enumerate(keys.split()):
        rng=np.random.default_rng(9001+school*10+k)
        dt=delay[k]/20
        dur=dt+[1.12,.91,1.04,1.12,1.4,1.96][k]
        y=np.zeros(int(sr*dur))
        f=roots[k]

        def shape(start,length,amp,attack,decay):
            a=max(0,int(start*sr));b=min(len(y),a+int(length*sr))
            t=np.arange(b-a)/sr
            env=amp*(1-np.exp(-t/attack))*np.exp(-t/decay)*np.clip((length-t)*45,0,1)
            return slice(a,b),t,env

        def note(a,d,g,freq,bend=0,attack=.012,tail=.32,swirl=0):
            s,t,env=shape(a,d,g,attack,tail)
            phase=2*np.pi*freq*(t+bend*(t*t/(2*d)))+swirl*np.sin(29*t)
            y[s]+=np.sin(phase)*env

        def rush(a,d,g,lo,hi,attack=.04,tail=.43,flutter=0):
            s,t,env=shape(a,d,g,attack,tail)
            freqs=np.fft.rfftfreq(len(t),1/sr)
            spectrum=np.fft.rfft(rng.normal(size=len(t)))
            spectrum*=np.exp(-(freqs/hi)**2)*np.minimum(1,(freqs/lo)**2)
            v=np.fft.irfft(spectrum,n=len(t))
            y[s]+=v/(np.std(v)+1e-7)*env*(1+flutter*np.sin(33*t+.6*np.sin(t*21)))

        if dt:
            rush(0,dt+.03,.22,92,740+260*school,dt*.47,dt*1.5)
            note(0,dt+.07,.11,f*.68,.55,.09,dt*1.8)
        note(dt,.63,.36,82+5*k,-.59,.003,.085)
        if school==0:
            rush(dt,.89,.53,48,420+56*k,.018,.34,.23)
            rush(dt,.79,.13,680,3600,.03,.35)
            note(dt,.94,.18,f,-.41,.016,.28,1.4)
            for _ in range(12+k*4):
                rush(dt+rng.uniform(0,.68),.043,rng.uniform(.028,.12),640,4600,.001,.012)
            if k in (3,4,5):
                note(dt+.07,1.2,.22,f*1.5,.1,.11,.44,.28)
                rush(dt+.12,dur-dt-.14,.23,80,540,.15,.65)
            if k==5:
                for j,u in enumerate([2,3,4,6,8]):
                    note(dt+.083*j,1.3,.16,f*u,.03,.03,.6,.11)
        elif school==1:
            rush(dt,.91,.12,820,6500,.025,.4,.15)
            for j,u in enumerate(([1,2.01,3,4.52],[2,3,4,6.01],[3,2,1.5,1],
                                  [1,1.5,2.5,3],[2,4,3,2],[4,3,2,1.5,1])[k]):
                start=dt+.036*j
                for partial,vol in ((1,.24),(2.01,.058),(3.96,.034)):
                    note(start,dur-start,vol,f*u*partial,-.025,.002,.22+k*.043)
            for _ in range(6+k):
                note(dt+rng.random()*.47,.14,.045,rng.uniform(1500,5900),-.18,.001,.037)
            if k>2:rush(dt,1.03,.22,106,525,.035,.43)
        elif school==2:
            rush(dt,1,.32,78,1000,.034,.43,.32)
            rush(dt,.87,.15,780,4900,.018,.3)
            for _ in range(12+k*4):
                start=dt+rng.random()**1.5*.72
                note(start,.107,rng.uniform(.035,.13),rng.uniform(310,1520),rng.uniform(.4,1.65),.002,.03)
            for j,u in enumerate([1,1.5,2,3]):
                note(dt+j*.076,dur-dt-.24,.12,f*u,.06,.05,.38,.20)
            if k in (1,5):note(dt,1.09,.29,f,-.62,.08,.56,.27)
        else:
            rush(dt,.95,.15,504,3500,.03,.4,.67)
            for j,u in enumerate(([1,1.33,1.5],[1,1.5,1.06],[1,1.5,2,2.5],[1,2,1.5],
                                  [1,2,3],[1,1.5,2,3,4,5])[k]):
                start=dt+.087*j
                note(start,dur-start,.3,f*u,-.02,.006,.15+k*.066,.05)
                note(start,dur-start,.088,2.01*f*u,.01,.004,.119+k*.038)
                rush(start,.18,.18,80,630,.003,.06)
            if k in (0,3,4):rush(dt,.38,.45,62,440,.006,.128)
        # Sparse early reflections, low-level tail and a soft limiter.
        for delay_s,level in ((.046,.18),(.087,.105),(.131,.073),(.187,.044)):
            n=int(delay_s*sr)
            y[n:]+=level*y[:-n].copy()
        y*=np.minimum(1,np.arange(len(y))[::-1]/(sr*.11))
        y=np.tanh(y*.93)
        y*=min(.82/np.max(np.abs(y)),.122/np.sqrt(np.mean(y*y)))
        sf.write(OUT/(key+'.ogg'),y,sr,format='OGG',subtype='VORBIS')
        test,rate=sf.read(OUT/(key+'.ogg'))
        assert rate==sr and test.ndim==1 and np.max(np.abs(test))<1
        print(key, len(test), round(20*np.log10(np.sqrt(np.mean(test*test))),1))
