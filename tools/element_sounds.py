"""Print the Drakebond elemental foley library. Python 3, numpy, scipy, soundfile.
The sources are procedural pressure waves, granular textures, a nonlinear glottal
model, water/stone resonators and a seeded room impulse. No sampled recordings.
All renders are mono so the game can position them in the world.
"""
import numpy as np
from pathlib import Path
from scipy import signal
from scipy.ndimage import maximum_filter1d
import soundfile as sf

OUT=Path(__file__).resolve().parents[1]/'src/main/resources/assets/drakebond/sounds/skills'
OUT.mkdir(parents=True,exist_ok=True)
SR=44100
pi=np.pi

def band(data,low,high):
    return signal.sosfilt(signal.butter(2,[low,high],btype='bandpass',fs=SR,output='sos'),data)

def norm(x):
    return x/(np.mean(x*x)**.5+1e-10)

class Take:
    def __init__(self,length,seed):
        self.mix=np.zeros(int(SR*length))
        self.rng=np.random.default_rng(seed)
        self.u=self.rng.uniform

    def fragment(self,start,sec):
        i=int(start*SR)
        count=min(len(self.mix)-i,int(sec*SR))
        assert i>=0 and count>2
        return self.mix[i:i+count], np.arange(count)/SR

    def curve(self,t,rate):
        n=max(3,int(t[-1]*rate)+2)
        return np.interp(t,np.linspace(0,t[-1],n),self.rng.normal(size=n))

    def rush(self,start,duration,level,low,high,rise,tail,flutter=12,depth=.32):
        buf,t=self.fragment(start,duration)
        src=norm(band(self.rng.normal(size=len(t)),low,high))
        air=(1-np.exp(-t/rise))**1.25*np.exp(-t/tail)
        air*=np.minimum(1,np.maximum(0,(duration-t)/min(.14,duration*.3)))
        air*=np.clip(1+depth*self.curve(t,flutter),.22,1.9)
        buf+=level*src*air

    def sweep(self,at,duration,level,down=False):
        # A crest moves through dark air, grit, hiss and the trailing eddy.
        layers=[(60,540,.74),(280,1350,.72),(910,3500,.54),(2200,7100,.26)]
        for k,(lo,hi,gain) in enumerate(layers[::-1] if down else layers):
            buf,t=self.fragment(at,duration)
            mid=.36+.083*k
            env=np.exp(-((t/duration-mid)/(.19-.015*k))**2)
            gust=.9+.3*self.curve(t,38)
            buf+=norm(band(self.rng.normal(size=len(t)),lo,hi))*env*gust*level*gain

    def sub(self,at,level,freq,decay):
        buf,t=self.fragment(at,decay*5)
        f=freq*(.82+.28*np.exp(-t/.16)+1.2*np.exp(-t/.028)+.032*self.curve(t,39))
        p=np.cumsum(f)*(2*pi/SR)
        buf+=level*np.tanh(1.45*np.sin(p)+.42*np.sin(1.93*p+.65))*(1-np.exp(-t/.006))*np.exp(-t/decay)

    def quake(self,at,level,scale=1):
        self.sub(at,level*.78,61*scale,.29/scale)
        self.rush(at,1.31,level*.88,33,154*scale,.009,.29)
        self.rush(at+.011,.84,level*.47,87,437*scale,.007,.21)
        self.rush(at,.26,level*.45,235,2400*scale,.002,.048,67)
        self.rush(at+.083,.91,level*.35,51,240*scale,.067,.41,18)

    def particles(self,at,sec,count,level,kind):
        # Discrete impacts on brittle, wet, woody or sparking material.
        params={'ice':(735,4140,.027,8950),'sleet':(1200,4800,.019,9400),
                'wood':(130,780,.025,2310),'fire':(240,1980,.019,5110),
                'water':(375,2170,.018,3240),'leaf':(1000,3100,.013,7300)}
        a,b,decay,limit=params[kind]
        for j in range(count):
            u=self.u(0,1)
            freq=np.exp(self.u(np.log(a),np.log(b)))
            time=at+sec*u**1.37
            if time>(len(self.mix)-32)/SR:continue
            tau=decay*self.u(.36,1.57)
            buf,t=self.fragment(time,tau*5)
            size=level*self.u(.2,1.12)*(1-.69*u)*(a/freq)**.25
            hit=norm(band(self.rng.normal(size=len(t)),max(68,freq*.62),limit))
            env=(1-np.exp(-t/.00047))*np.exp(-t/tau)
            if kind=='water':
                p=2*pi*freq*(t+.25*t*t/tau)
                buf+=size*(.52*np.sin(p)+.34*hit)*env
            elif kind in ('ice','sleet','wood'):
                p=2*pi*freq*t
                modes=np.sin(p)+.57*np.sin(p*self.u(1.67,2.1))+.3*np.sin(p*self.u(2.4,3.8))
                buf+=size*(.52*hit*np.exp(-t/(tau*.56))+.58*modes)*env
            else:
                buf+=size*hit*env

    def fracture(self,at,level,weight=1):
        # Initial stress crack, lower buckling timber/ice, then scattering chips.
        self.rush(at,.21,level*.77,235,3800*weight,.0008,.038,84)
        self.rush(at+.006,.28,level,110,740*weight,.002,.074,43)
        self.rush(at+.027,.21,level*.28,1340,7700,.001,.052)
        self.particles(at,.27,20,level*1.22,'ice')
        self.particles(at+.056,.39,23,level*.6,'sleet')
        self.sub(at+.023,level*.67,95*weight,.095)

    def grind(self,at,seconds,level,base=134):
        # Uneven tension of ice sheets. Slowly changing, inharmonic scraped modes.
        buf,t=self.fragment(at,seconds)
        fric=self.rng.normal(size=len(t))
        grain=norm(band(fric,base,base*7))
        contour=np.sin(pi*t/seconds)**.9*np.clip(.68+.32*self.curve(t,16),0,1)
        pressure=base*(1+.11*self.curve(t,5)+.013*self.curve(t,49))
        p=np.cumsum(pressure)*(2*pi/SR)
        body=grain*.34
        for n,g in ((1,.49),(1.72,.38),(2.65,.23),(4.33,.16),(7.13,.14)):
            body+=g*np.sin(p*n+.78*self.curve(t,95))
        buf+=level*contour*np.tanh(body*1.56)

    def growl(self,at,seconds,level,base=46):
        buf,t=self.fragment(at,seconds)
        r=t/seconds
        pitch=base*(1.12+.32*np.sin(r*pi*1.3)-.29*r+.064*self.curve(t,38)+.021*self.curve(t,180))
        p=np.cumsum(pitch)*(2*pi/SR)
        pulses=np.tanh(np.sin(p)+.53*np.sin(p*.51+.4)+.47*np.sin(2.13*p))
        throat=signal.lfilter([1,-.988],[1],pulses)
        grit=self.rng.normal(size=len(t))
        throat=norm(throat)+.39*grit*(1+.42*np.sin(.43*p))
        raw=.78*norm(band(throat,72,232))+.49*norm(band(throat,310,565))
        raw+=.23*norm(band(throat,721,1044))+.16*norm(band(throat,1920,2980))
        env=(1-np.exp(-t/.059))*(1-r)**.63*(.82+.16*self.curve(t,9))
        buf+=np.tanh(raw*1.13)*level*env

    def flakes(self,at,sec,level):
        self.rush(at,sec,level,940,6900,.012,sec*.43,39,.63)
        self.particles(at,sec,46,level*1.5,'sleet')
    def surge(self,at,sec,level):
        self.rush(at,sec,level,48,346,.06,sec*.44,11)
        self.rush(at+.027,sec,level*.52,315,2510,.046,sec*.39,28)
        self.rush(at+.02,sec,level*.33,1260,6400,.075,sec*.55,61,.45)
        self.particles(at,sec,164,level*.59,'water')
    def bark(self,at,level):
        self.rush(at,.32,level,112,610,.002,.074,56)
        self.rush(at,.24,level*.44,540,4700,.001,.041,75)
        self.particles(at,.28,11,level*1.29,'wood')
        self.sub(at,level*.74,self.u(78,116),.078)

    def frostline(self,at,duration,level):
        # Dispersive, skittering fractures on a sheet of tensioned ice.
        rng=self.rng
        for k in range(10):
            offset=self.u(.0,.21)
            span=duration*self.u(.28,.92)
            buf,t=self.fragment(at+offset,span)
            u=t/span
            freq=self.u(290,940)+(self.u(1700,4300)-1420*u)*np.exp(-u*self.u(6,23))
            phase=np.cumsum(freq*(1+self.curve(t,223)*.045))*2*pi/SR
            transient=norm(band(rng.normal(size=len(t)),2900,11100))
            grain=np.clip(.68+.5*self.curve(t,112),0,1.3)
            env=np.minimum(1,t/.0008)*(1-u)**2*np.exp(-2*u)
            buf+=level*self.u(.14,.37)*env*grain*(np.sin(phase)+.33*np.sin(phase*1.72)+.37*transient)
        # Loose shards bounce with diminishing energy and pitch scatter.
        for j in range(17):
            start=at+self.u(.08,.51)*duration
            freq=self.u(1470,5360)
            for n in range(3):
                delay=(.052*n-.008*n*n)*self.u(.87,1.18)
                decay=self.u(.005,.023)
                buf,t=self.fragment(start+delay,decay*5)
                p=t*freq*2*pi
                env=np.minimum(1,t/.0004)*np.exp(-t/decay)
                buf+=level*.5**n*self.u(.15,.83)*env*(np.sin(p)+.52*np.sin(1.47*p+.3)+.29*np.sin(p*2.15))

    def liquid(self,at,seconds,level,deep=False):
        # Each collapsing pocket of air excites a damped surface resonance.
        for k in range(int(324*seconds)):
            scale=self.u(.65,1.4)
            r=self.u(0,1)
            f=np.exp(self.u(np.log(205 if deep else 360),np.log(2180 if deep else 4340)))
            if k%17==0:f*=.76
            decay=min(.032,self.u(8,21)/f)
            delta=at+seconds*r
            if delta+.001>=len(self.mix)/SR:continue
            buf,t=self.fragment(delta,decay*4)
            pulse=self.u(.015,.097)
            p=2*pi*f*t*(1+pulse*t/decay)
            env=np.minimum(1,t/.0009)*np.exp(-t/decay)
            env*=level*(.048+.21*self.u(0,1)**4)*(.16+.84*np.sin(pi*r)**.52)
            buf+=env*(np.sin(p)+.16*np.sin(p*2.08))*scale

    def timber(self,at,seconds,level):
        # Stick/slip friction. The gaps between groans widen as tension releases.
        loc=0
        f=self.u(133,258)
        while loc<seconds*.95:
            r=loc/seconds
            period=(.004+.052*r*r)*self.u(.68,1.39)
            buf,t=self.fragment(at+loc,.086)
            slip=self.u(.8,1.15)
            p=2*pi*t*slip*f*(1+.64*r)
            grain=norm(band(self.rng.normal(size=len(t)),400,2800))
            v=np.sin(p)+.75*np.sin(2.42*p)+.33*np.sin(p*3.97)+.46*grain
            buf+=level*self.u(.17,.61)*v*np.exp(-t/.012)*np.minimum(1,t/.0007)*np.sin(pi*r)**.6
            loc+=period
    def air(self,at,seconds,level,body):
        # Formant drift through a breath instead of a fixed note.
        buf,t=self.fragment(at,seconds)
        u=t/seconds
        rates=body*(1+.052*self.curve(t,5)+.013*self.curve(t,23)+.09*np.sin(pi*u))
        p=np.cumsum(rates)*2*pi/SR
        v=np.zeros(len(t))
        for mode,weight in [(1,.7),(1.54,.48),(1.92,.32),(3.1,.19),(5.4,.15)]:
            v+=np.sin(mode*p+2*self.curve(t,19))*weight
        buf+=v*np.sin(pi*u)**1.37*level

    def finish(self,key,room,wet):
        # Diffuse reflections with frequency-dependent decay. Keep the attack dry.
        t=np.arange(int(SR*room))/SR
        impulse=self.rng.normal(size=len(t))
        ir=band(impulse,64,885)*np.exp(-6.2*t/room)+band(impulse,850,5900)*.32*np.exp(-10*t/room)
        ir[t<.031]=0
        ir=ir/np.linalg.norm(ir)
        y=self.mix+signal.fftconvolve(self.mix,ir)[:len(self.mix)]*wet
        for ms,g in ((.046,.135),(.097,.086),(.177,.059)):
            n=int(ms*SR)
            y[n:]+=self.mix[:-n]*g
        y=band(y,32,14400)
        y=norm(y)*.16
        v=maximum_filter1d(np.abs(y),size=2100)
        gain=np.minimum(1,(.93/np.maximum(v,.03))**.81)
        w=signal.windows.hann(1251);gain=signal.fftconvolve(gain,w/w.sum(),mode='same')
        y=np.tanh(y*gain*1.19)
        y*=np.clip(np.arange(len(y))[::-1]/(SR*.23),0,1)
        y*=min(.80/np.max(np.abs(y)),.122/np.sqrt(np.mean(y*y)))
        sf.write(OUT/(key+'.ogg'),y,SR,format='OGG',subtype='VORBIS')
        test,rate=sf.read(OUT/(key+'.ogg'))
        assert rate==SR and test.ndim==1 and np.max(np.abs(test))<1
        print(key, len(test), round(20*np.log10(np.sqrt(np.mean(test*test))),1))

def ice(key):
    a=Take({'frost':2.37,'lance':1.68,'prison':2.38,'shell':2.04,'blizzard':4.8,
            'zero':3.70,'ice_hit':1.27,'shatter':2.19,'ice_tap':.72}[key],404+len(key)*39)
    if key=='frost':
        a.fracture(.008,.44,1.22)
        a.rush(.02,1.26,.69,107,947,.061,.9,28)
        a.sweep(.01,.65,.56)
        a.growl(.019,1.18,.56,56)
        a.rush(.12,1.18,.26,1240,8070,.12,.8,45,.4)
        a.particles(.17,1.22,74,.41,'sleet')
        a.fracture(.87,.41,.78);a.grind(.37,1.06,.46,106)
    if key=='lance':
        a.grind(0,.43,.69,251);a.sweep(0,.65,.43)
        a.fracture(.405,.79,1.22)
        a.sweep(.339,.36,.91,True)
        a.flakes(.54,.65,.13)
    if key=='prison':
        a.grind(.0,.71,.76,112)
        for t,g in ((.08,.24),(.22,.38),(.4,.51),(.49,.72),(.68,.42),(.78,.32)):
            a.fracture(t,g,a.u(.69,1.1))
        a.quake(.44,.8,.86)
        a.grind(.55,1.15,.42,155)
        a.flakes(.76,1.1,.22)
    if key=='shell':
        a.rush(0,.35,.6,68,950,.089,.37)
        for j in range(6):
            a.fracture(.19+j*.073,.44+j*.05,1.2-.059*j)
        a.grind(.1,.77,.57,170);a.quake(.58,.68,1.21)
        a.particles(.66,.62,35,.23,'ice')
    if key=='blizzard':
        a.fracture(.44,.59);a.growl(.02,1.43,.33,49)
        a.rush(0,4,.72,45,375,.43,1.97,6,.22)
        a.rush(.15,3.98,.51,510,2900,.39,1.95,9,.23)
        for t,amp in ((.21,.38),(1.15,.35),(1.99,.23),(2.82,.16)):
            a.sweep(t,1.12,amp,True)
            a.flakes(t+.3,1.04,amp*.44)
            a.grind(t+.17,.96,amp*.45,216)
    if key=='zero':
        a.sweep(.0,.95,.52)
        a.grind(.0,.83,.88,93)
        a.growl(.28,1.5,.84,36)
        a.fracture(.24,.21)
        a.quake(.67,1.55,.72)
        a.fracture(.66,1.16,.85)
        a.rush(.71,1.83,.56,430,4800,.04,.5,34)
        for t in (.76,.88,1.05,1.39):a.fracture(t,.63*(1.55-t),a.u(.62,1.25))
        a.grind(.8,2.4,.48,81)
        a.particles(.95,1.7,120,.58,'ice')
        a.flakes(1.05,1.78,.24)
    if key=='ice_hit':
        a.fracture(.001,.81);a.sub(.023,.8,91,.12);a.flakes(.11,.64,.17)
    if key=='ice_tap':
        a.fracture(.001,.75,1.28)
    if key=='shatter':
        a.fracture(0,.87,.79);a.quake(.021,.86,.92);a.fracture(.075,.62)
        a.particles(.09,1.4,79,.62,'ice');a.flakes(.15,1.21,.22)
    a.mix*=.67
    if key=='frost':
        a.frostline(.003,.71,.37)
        a.frostline(.71,.91,.36)
        a.air(.08,1.34,.4,301)
    elif key=='lance':
        a.frostline(.385,.92,.72)
    elif key=='prison':
        a.frostline(.05,.82,.39)
        a.frostline(.47,.86,.54)
        a.air(.31,1.51,.35,226)
    elif key=='shell':
        a.frostline(.18,.72,.54)
        a.frostline(.64,.79,.43)
    elif key=='zero':
        a.air(.045,.76,.53,167)
        a.frostline(.635,.88,.92)
        a.frostline(.83,1.76,.51)
    elif key=='blizzard':
        a.air(.15,3.8,.29,274)
        for t in (.38,1.25,2.4):a.frostline(t,1.2,.09)
    elif key=='shatter':
        a.frostline(0,.84,.93);a.frostline(.21,1.47,.65)
    else:a.frostline(0,.4,.6)
    a.finish(key,1.84 if key in ['zero','blizzard'] else .91,.34)

def fire(key):
    a=Take({'flame':2.17,'fang':1.58,'trail':2.1,'mantle':2.96,'meteor':3.1,
            'phoenix':3.48,'fire_hit':1.85,'bite':.95,'blast':1.88}[key],731+len(key)*101)
    if key=='flame':
        a.quake(0,.68,1.2);a.growl(.02,1.23,.9)
        a.rush(.004,1.21,.82,78,1200,.048,1.46,12,.19)
        a.rush(.13,1.04,.38,1200,5250,.18,.79,47)
        a.particles(.09,1.44,75,.71,'fire')
    if key=='fang':
        a.growl(0,.77,1.15,61);a.sweep(.045,.5,.61,True);a.particles(.2,.8,24,.6,'fire')
        a.sub(.25,.55,105,.19)
    if key=='bite':
        a.bark(.0,.49);a.bark(.052,.79);a.rush(.045,.47,.35,77,1820,.018,.12)
        a.particles(.075,.44,28,.62,'fire')
    if key=='trail':
        a.rush(0,1.37,.54,46,412,.07,.61,31)
        a.sweep(0,.58,.73,True);a.sweep(.12,1.21,.46);a.sub(.25,.79,54,.36)
        a.particles(.255,1.47,106,.64,'fire')
    if key=='mantle':
        a.growl(.01,1.3,.51);a.quake(.287,.53)
        for t,g in [(0,.46),(.34,.34),(.89,.25),(1.49,.18)]:
            a.sweep(t,.89,g);a.particles(t+.29,.87,49,g*1.1,'fire')
        a.rush(.33,2.29,.86,37,390,.17,1.25,8)
    if key=='meteor':
        a.grind(.0,.92,.41,89);a.growl(.05,1.42,.72,48)
        a.quake(.665,.88,.78)
        for i in range(4):a.sweep(.64+i*.33,.78,.38-.05*i,True)
        a.particles(.72,1.86,90,.33,'fire')
    if key=='fire_hit' or key=='blast':
        a.quake(.008,1.26,.91 if key=='blast' else .74)
        a.rush(.011,.78,.55,159,2300,.012,.22)
        a.particles(.073,.93,61,.64,'fire')
        if key=='blast':a.sweep(.02,.88,.49)
        else:a.bark(.047,.55);a.particles(.077,1.21,30,.37,'wood')
    if key=='phoenix':
        a.growl(.0,1.03,.86,55)
        a.sweep(.03,1.19,.67);a.quake(.689,1.17,.77)
        a.particles(.68,1.7,95,.65,'fire')
        a.sweep(.61,.74,.57,True);a.sweep(1.01,1.22,.31,True)
        a.growl(.77,1.73,.54,32)
    a.mix*=.8
    if key in ['flame','mantle','meteor','phoenix']:
        a.growl(.019,1.49,.84,56)
        a.particles(.31,1.34,115,.39,'fire')
    if key=='trail':a.particles(.32,1.31,73,.51,'fire')
    a.finish(key,1.41,.24)

def water(key):
    a=Take({'jet':1.9,'vortex':3.64,'wave':3.02,'cleanse':2.51,'dome':2.86,
            'depths':3.32,'water_hit':1.71}[key],123+len(key)*42)
    if key=='jet':
        a.sub(.007,.67,84,.18);a.surge(.01,1.36,.98)
        a.rush(.12,1.16,.42,399,4240,.11,.73,50)
    if key=='vortex':
        a.surge(.03,2.89,.67);a.grind(.04,1.13,.37,75)
        for j in range(5):
            a.sweep(.12+j*.49,.88,.41-.052*j,True)
            a.particles(.31+j*.5,.48,61,.35,'water')
        a.quake(.328,.41)
    if key=='wave':
        a.growl(.0,.92,.52);a.sweep(.07,.87,.57)
        a.quake(.418,.76,.7);a.surge(.434,2.16,.81)
        a.rush(.54,1.8,.56,69,1013,.34,.94,9)
        a.particles(1.05,1.47,122,.45,'water')
    if key=='cleanse':
        a.sweep(0,.68,.44);a.sub(.297,.52,70,.18)
        a.surge(.31,1.12,.33)
        a.particles(.412,1.64,95,.52,'water')
        a.rush(.41,1.5,.15,2000,8400,.12,.84)
    if key=='dome':
        a.sub(.268,.86,83,.51);a.rush(.01,2.4,.64,69,495,.18,.86,10)
        a.sweep(.1,.66,.55,True)
        a.particles(.33,1.98,172,.56,'water')
        a.grind(.28,1.6,.24,75)
    if key=='depths':
        a.surge(.0,1.5,.71)
        a.rush(.28,2.6,.49,57,331,.37,1.34)
        for j in range(4):
            t=.69+j*.6
            a.sub(t,.91,79-j*6,.125);a.particles(t,.34,31,.38,'water')
        a.grind(.69,1.87,.35,95)
    if key=='water_hit':
        a.quake(.02,.8);a.surge(0,1.18,.94);a.sweep(.01,.58,.45,True)
    a.mix*=.59
    if key=='cleanse':
        a.liquid(.18,1.73,.98)
        a.air(.08,1.91,.094,419)
    elif key=='depths':
        a.liquid(.24,2.58,.65,True)
        a.liquid(.32,1.75,.28)
        a.air(.1,2.41,.20,75)
    elif key=='wave':
        a.liquid(.58,1.82,.79);a.liquid(.34,1.72,.34,True)
    elif key=='vortex':
        a.liquid(.05,3,1.1,True);a.liquid(.4,2.7,.62)
    elif key=='jet':a.liquid(.024,1.26,.94)
    elif key=='dome':
        a.liquid(.24,1.87,.56,True)
        a.air(.12,2.21,.21,131)
    else:a.liquid(.03,1.28,1.1)
    a.finish(key,.93,.14)
def wood(key):
    a=Take({'roots':2.09,'spores':2.83,'grace':2.53,'guards':2.81,'thorns':2.18,'tree':4.85,
            'decay':2.48,'wood_hit':.83}[key],930+len(key)*75)
    if key=='roots':
        a.rush(.02,.57,.45,315,4700,.093,.37)
        for t in [.41,.492,.71]:
            a.bark(t,a.u(.43,.97))
        a.grind(.36,.86,.54,95)
        a.particles(.46,1.1,52,.59,'leaf')
    if key=='spores' or key=='grace':
        a.sweep(.0,.91,.47)
        a.surge(.28,1.25,.25)
        a.rush(.15,1.94,.34,309,2470,.18,.85,19,.49)
        a.particles(.2,1.7,144,.36,'leaf')
        a.particles(.31,1.56,82,.23,'wood')
        if key=='spores':a.sub(.4,.6,89,.22);a.grind(.41,.69,.36,179)
        if key=='grace':a.growl(.01,1.47,.18,39);a.particles(.25,1.89,85,.28,'water')
    if key=='guards':
        a.grind(.0,.85,.58,131);a.growl(.31,1.34,.4,42)
        for t in [.57,.78,1.06]:
            a.bark(t,.93);a.sub(t+.038,.81,68,.22);a.particles(t,.67,25,.4,'leaf')
        a.rush(.61,1.43,.44,83,516,.106,.57)
    if key=='thorns':
        a.sweep(.0,.57,.36)
        for t in [.13,.23,.47,.65]:a.bark(t,.68)
        a.particles(.31,.82,57,.56,'wood');a.particles(.19,1.11,56,.41,'leaf')
    if key=='tree':
        a.growl(.11,1.28,.42,40);a.quake(.68,.87,.69)
        for k in range(11):
            a.bark(.76+.18*k,.85-k*.045)
        a.grind(.85,1.85,.61,104)
        a.rush(1.25,2.77,.44,69,730,.38,1.5,17)
        a.rush(1.86,2.46,.38,924,8840,.53,1.18,26)
        a.particles(1.58,2.39,240,.42,'leaf')
        a.particles(2.26,1.91,120,.32,'water')
    if key=='decay':
        a.rush(.03,1.91,.37,270,4830,.091,.76,12,.47)
        a.particles(.0,1.91,170,.59,'leaf');a.grind(.05,1.45,.38,92)
        a.bark(.33,.51);a.bark(.86,.43)
    if key=='wood_hit':a.bark(.0,.87);a.particles(.08,.51,25,.34,'wood')
    a.mix*=.53
    if key=='roots':
        a.timber(.05,.56,.45);a.timber(.42,.92,.58)
    elif key=='guards':
        a.timber(.05,.87,.94);a.timber(.64,.67,.67)
        a.growl(.53,1.76,.64,51)
    elif key=='grace':
        a.air(.035,1.93,.22,217);a.rush(.04,1.86,.11,420,3100,.24,.55,8);a.liquid(.08,1.04,.34)
    elif key=='spores':
        a.air(.24,1.65,.23,133);a.timber(.12,.42,.33)
    elif key=='tree':
        a.timber(.28,1.58,.8);a.timber(1.09,1.51,.82)
        a.air(1.07,2.99,.29,186)
    elif key=='thorns':a.timber(.03,.82,.59);a.rush(.1,1.28,.21,1760,7700,.06,.37,31)
    elif key=='decay':a.timber(.061,1.37,.69)
    else:a.timber(.002,.26,.45)
    a.finish(key,1.25,.23)

def arcana(key):
    a=Take({'arcane':2.24,'roar':3.72,'ritual':4.8,'arcane_hit':1.79}[key],998+len(key)*53)
    if key=='roar':
        a.growl(.0,2.47,1.1,38);a.growl(.16,1.84,.74,59)
        a.quake(.085,.89);a.rush(.27,2.6,.47,46,699,.18,1)
    if key=='arcane':
        a.sweep(0,.66,.47)
        a.grind(.0,.85,.64,111)
        a.quake(.07,.54,1.39)
        a.particles(.1,1.24,66,.31,'sleet')
    if key=='arcane_hit':
        a.quake(.021,.76,.9);a.fracture(.014,.68,.8);a.grind(.013,.95,.46,116)
    if key=='ritual':
        for k in range(3):
            a.sweep(k*.87,.97,.19+k*.062)
            a.grind(k*.8,1.13,.19+k*.05,85+k*12)
        a.rush(.07,3.43,.32,46,373,1.1,3.2)
        a.particles(1,2.41,88,.23,'sleet')
        a.sweep(2.34,1.38,.49)
        a.quake(3.14,.91);a.growl(3.13,1.21,.57,50)
    a.finish(key,1.92,.48)

if __name__=='__main__':
    for render,keys in (
        (ice,'frost lance prison shell blizzard zero ice_hit shatter ice_tap'),
        (fire,'flame fang trail mantle meteor phoenix fire_hit bite blast'),
        (water,'jet vortex wave cleanse dome depths water_hit'),
        (wood,'roots spores grace guards thorns tree decay wood_hit'),
        (arcana,'arcane roar ritual arcane_hit')):
        for name in keys.split():render(name)
