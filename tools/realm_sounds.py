"""Original spatial foley for the last four Drakebond breeds. Run from tools/.
Only procedural signals, no sampled material. Reuse the master chain of element_sounds."""
import numpy as np
from element_sounds import Take, SR, band, norm, pi

LENGTHS={
    'leech':1.94,'veil':2.73,'dread':3.21,'double':2.31,'echo':2.72,'army':4.05,
    'erupt':2.43,'chains':1.91,'wither':2.33,'bastion':2.29,'rift':3.98,
    'bolt':1.82,'blade':1.61,'dash':1.85,'dive':2.05,'tempest':4.19,
    'blink':1.59,'miasma':2.17,'gravity':2.96,'seal':2.42,'collapse':4.46,
    'ghost_hit':.98,'soul_break':1.88,'magma_hit':1.24,'chain_snap':1.04,
    'thunder_hit':1.49,'gale_hit':1.42,'warp_hit':1.26,'void_break':2.99
}

class Reel(Take):
    def breath(self,at,duration,level,base,fall=False):
        # The mouth closes on an exhale, from open low vowels to a thin, aspirated tail.
        b,t=self.fragment(at,duration)
        k=t/duration
        u=1-k if fall else k
        env=np.sin(pi*k)**.81*np.clip(.8+.24*self.curve(t,11),.26,1)
        pitch=base*(.72+.38*u+.06*np.sin(t*23)+.035*self.curve(t,14))
        carrier=2*pi*np.cumsum(pitch)/SR
        voiced=np.zeros_like(t)
        for n,r in enumerate([.497,1,1.016,1.47,2.073]):
            p=carrier*r+self.curve(t,13)*.94+self.u(0,6)
            voiced+=np.tanh(2.5*np.sin(p)+.55*np.sin(2*p+.31))/(1+n*.33)
        w=norm(voiced)+self.rng.normal(size=len(t))*.65
        air=norm(band(w,90,425))*.51+norm(band(w,420,660))*(.36-.29*u)
        air+=norm(band(w,817,1084))*(.05+.28*u)+norm(band(w,1600,3380))*.13
        b+=air*env*level

    def links(self,at,count,length,level,base):
        # Individual bent links and the rasp of metal slipping under tension.
        for j in range(count):
            dt=(j/count)**1.37
            when=at+length*dt
            b,t=self.fragment(when,.48)
            hit=self.u(.41,1.18)*level*(1-.59*dt)
            pitch=base*self.u(.8,1.2)
            v=np.zeros(len(t))
            for ratio,amp in [(1,.54),(1.72,.46),(2.81,.28),(4.97,.2),(7.13,.14)]:
                v+=np.sin(2*pi*pitch*ratio*t+self.u(0,5))*np.exp(-t*(8+3.89*ratio))*amp
            v+=norm(band(self.rng.normal(size=len(t)),390,6360))*.45*np.exp(-78*t)
            b+=v*hit*(1-np.exp(-t/.00073))
        self.rush(at,length+.18,.24*level,247,1890,.008,.156,91,.56)

    def thunder(self,at,level,distant=False):
        # Multiple uneven returns with progressively less top end.
        if not distant:
            self.rush(at,.137,.74*level,410,8200,.0013,.021,113,.39)
            for off in [0,.013,.047,.165]:
                self.rush(at+off,.39,level*(.65-off),110,2460,.002,.062,77,.53)
        self.sub(at+.011,.72*level,56,.19)
        for shift in range(6):
            pos=at+.048+shift*.112+self.u(0,.053)
            self.rush(pos,1.19,level*self.u(.41,.89),39,481/(1+shift*.5),.016+.015*shift,.18+.024*shift,20,.59)

    def sink(self,at,duration,level,base,reverse=False):
        # A low spectral smear with tearing edges, tuned well below the attack transient.
        buf,t=self.fragment(at,duration)
        u=t/duration
        if reverse:u=1-u
        p=2*pi/SR*np.cumsum(base*(1.15-.63*u+.094*self.curve(t,12)))
        grains=norm(band(self.rng.normal(size=len(t)),74,549))
        mix=np.zeros_like(p)
        for ratio,g in ((1,.91),(1.51,.64),(2.132,.41),(3.45,.31),(5.157,.19)):
            mix+=g*np.sin(p*ratio+self.curve(t,31)*.39)
        buf+=np.tanh(.94*mix+.41*grains)*np.sin(pi*u)**.91*level

    def reverse(self,at,duration,strength,low=96,high=3500):
        b,t=self.fragment(at,duration)
        b+=norm(band(self.rng.normal(size=len(t)),low,high))*(t/duration)**2.32*strength*np.minimum(1,(duration-t)/.018)

def render(key):
    a=Reel(LENGTHS[key],9521+sum((j+7)*ord(s) for j,s in enumerate(key)))
    room,wet=1.42,.26
    if key=='leech':
        a.sweep(.0,.39,.61,True);a.reverse(.08,.99,.47,143,1560)
        a.breath(.015,1.22,.72,144,True);a.grind(.43,.88,.31,94)
        for n in range(4):a.sub(.018+n*.24,.44,83-n*7,.098)
        a.rush(.11,1.26,.15,1130,5680,.21,.8,17)
    if key=='veil':
        a.sweep(0,.68,.59,True);a.breath(.04,1.67,.43,169,True)
        a.air(.14,1.75,.41,114);a.sink(.1,1.2,.53,97)
        a.rush(.31,1.81,.33,470,4320,.19,.57,9)
        room,wet=2.19,.47
    if key=='dread':
        a.reverse(0,.39,.51);a.growl(.07,1.71,.89,41)
        a.quake(.37,.95,.79);a.breath(.29,1.84,.85,231,True)
        a.growl(.46,1.45,.64,77);a.rush(.44,1.97,.27,1300,3600,.08,.54)
        room,wet=2.83,.5
    if key=='double':
        for offset,pitch in [(0,147),(.264,185)]:
            a.sweep(offset,.54,.36,offset>0)
            a.breath(offset+.064,1.07,.6,pitch,offset>0);a.sub(offset+.073,.69,82,.152)
        a.rush(.24,1.15,.22,528,3560,.117,.53)
    if key=='echo':
        for j in range(3):
            off=j*.384
            a.sub(off,.91-j*.21,84-j*5,.25)
            a.air(.035+off,.8,.42-.09*j,178)
            a.rush(off,.63,.69-.21*j,159,2300-j*511,.008,.118,36)
        a.breath(.17,1.7,.3,171,True);a.particles(.36,1.1,39,.2,'sleet')
        room,wet=2.29,.49
    if key=='army':
        a.reverse(0,.59,.56,54,1649);a.quake(.57,1.18,.78)
        a.grind(.13,1.52,.62,75);a.rush(.22,2.5,.4,44,292,.33,1.46,19)
        for j in range(4):
            a.breath(.39+j*.229,1.74+.11*j,.48-j*.04,[98,123,176,145][j],j%2)
        a.growl(.72,2.2,.53,41);a.particles(.65,1.74,46,.37,'wood')
        room,wet=2.91,.54
    if key=='ghost_hit':
        a.sweep(0,.22,.46);a.sub(.071,.82,96,.093)
        a.breath(.03,.46,.39,132,True);a.rush(.07,.43,.4,380,2360,.003,.075)
    if key=='soul_break':
        a.reverse(0,.118,.41);a.fracture(.11,.55,.93)
        a.quake(.12,.79,1.13);a.breath(.03,.92,.6,217,True);a.particles(.141,.83,41,.16,'ice')

    if key=='erupt':
        a.grind(.008,.83,.62,66);a.reverse(.063,.38,.49,105,820)
        a.quake(.415,1.12,.81);a.fracture(.44,.67,1.24)
        a.rush(.45,1.4,.43,110,1102,.017,.56,9);a.particles(.4,.96,121,.46,'fire')
    if key=='chains':
        a.sweep(.0,.36,.33);a.links(.081,14,.36,1,449);a.links(.38,8,.57,.53,298)
        a.sub(.22,.85,82,.19);a.rush(.205,.85,.58,119,1895,.006,.136)
        a.grind(.32,.68,.58,152)
    if key=='wither':
        a.growl(.0,1.43,.93,55);a.rush(0,1.67,.52,68,894,.053,.91,17)
        a.rush(.04,1.26,.28,1107,5863,.088,.83,37)
        a.breath(.17,1.15,.39,122);a.particles(.01,1.03,122,.35,'fire')
    if key=='bastion':
        for j in range(3):
            at=.071+j*.214
            a.links(at,6,.14,.56,171+j*39)
            a.sub(at,.74,89-j*11,.168);a.rush(at,.33,.41,107,1500,.005,.089)
        a.grind(.22,.85,.51,104);a.quake(.55,.93,.9)
    if key=='rift':
        a.grind(0,1.48,.61,61);a.sink(.22,2.34,.53,79,True)
        a.reverse(.05,.56,.45);a.quake(.58,1.12,.81)
        a.growl(.72,1.81,.77,37);a.particles(.62,2.55,157,.63,'fire')
        a.rush(.67,2.45,.61,32,895,.31,1.2,15,.53)
        room,wet=2.75,.41
    if key=='magma_hit':
        a.quake(.015,.91,1.23);a.particles(.033,.69,42,.53,'fire')
        a.rush(.03,.63,.37,920,4770,.011,.14)
    if key=='chain_snap':
        a.links(.017,8,.13,.74,357);a.sub(.012,.66,112,.14)
        a.rush(.03,.36,.47,325,3096,.002,.064);a.grind(.05,.39,.3,170)

    if key=='bolt':
        a.reverse(.0,.214,.52,537,6206);a.particles(0,.325,39,.33,'sleet')
        a.thunder(.21,.89);a.sweep(.15,.43,.45)
    if key=='blade':
        a.sweep(0,.63,.66);a.sweep(.28,.353,.74,True)
        a.rush(.365,.72,.24,2170,9220,.009,.126,38)
        a.air(.045,.76,.34,264);a.sub(.34,.59,86,.123)
    if key=='dash':
        a.sweep(.0,.36,.83,True);a.sub(.09,.8,64,.18)
        a.rush(.09,1.31,.39,67,1332,.09,.46,13,.4)
        a.sweep(.33,.56,.67);a.rush(.24,.79,.24,1566,5900,.13,.36,31)
    if key=='dive':
        a.sweep(.0,.47,.36);a.sweep(.35,.76,.66,True)
        a.reverse(.11,.88,.37,86,914);a.air(.11,1.03,.39,138)
        a.breath(.083,1.2,.26,214,True);a.rush(.11,1.11,.29,1210,6800,.24,.63)
    if key=='tempest':
        a.reverse(.0,.58,.55,62,630);a.thunder(.61,1.14);a.thunder(1.82,.8,True)
        a.sweep(.05,1.38,.42);a.rush(.05,3.54,.35,53,332,.25,1.46,7,.54)
        a.air(.19,2.77,.21,116);a.rush(.78,2.52,.092,1668,6610,.46,1.19)
        room,wet=2.93,.36
    if key=='thunder_hit':
        a.thunder(0,.85);a.particles(.0,.25,17,.29,'fire')
    if key=='gale_hit':
        a.sweep(0,.31,.76,True);a.quake(.086,1.13,.97)
        a.rush(.12,.77,.39,219,2642,.041,.23)
        a.particles(.11,.63,48,.43,'wood')
    if key=='blink':
        a.reverse(.0,.17,.81,97,2736);a.sub(.18,.93,71,.147)
        a.sink(.02,.58,.72,146,True);a.sweep(.17,.48,.42,True)
        a.grind(.18,.69,.34,123);a.particles(.19,.57,31,.27,'sleet')
    if key=='miasma':
        a.sink(.0,.85,.67,131);a.sweep(.14,.72,.53)
        a.growl(.12,.98,.46,74);a.rush(.27,1.14,.42,157,1667,.016,.372)
        a.liquid(.24,.83,.57,True);a.particles(.26,.82,77,.27,'water')
    if key=='gravity':
        a.sink(.021,1.81,.78,114,True);a.air(.19,1.77,.35,139)
        a.grind(.27,1.21,.39,141);a.reverse(.31,1.4,.51,95,1900)
        a.rush(.21,1.49,.33,123,993,.1,.79)
        a.sub(1.76,.97,54,.213);a.rush(1.77,.71,.52,55,777,.009,.13)
    if key=='seal':
        a.sub(.06,.68,84,.18);a.sink(.03,1.21,.49,105)
        for i in [0,.38,.76]:
            a.links(.14+i,2,.14,.27,281);a.rush(.12+i,.62,.48,236,2301,.005,.089)
        a.grind(.24,1.45,.31,94)
    if key=='collapse':
        a.sink(0,3.85,.89,73,True);a.rush(.02,3.88,.63,33,274,.29,1.92,12)
        a.grind(.42,2.8,.63,87);a.rush(.13,2.12,.33,235,1670,.039,.41)
        a.breath(.19,2.51,.38,96,True);a.reverse(1.31,2.65,.53,132,2159)
        a.links(.42,7,.59,.22,218);a.particles(.72,2.32,113,.19,'fire')
        room,wet=2.43,.39
    if key=='warp_hit':
        a.reverse(.0,.094,.72,330,3736);a.sink(.0,.56,.84,134)
        a.sub(.093,.99,71,.166);a.rush(.08,.51,.51,178,1600,.006,.144)
        a.particles(.08,.37,24,.23,'sleet')
    if key=='void_break':
        a.reverse(.0,.107,.63,152,2999);a.quake(.112,1.4,.76)
        a.fracture(.126,.71,1.27);a.sink(.141,1.71,.66,95)
        a.rush(.13,1.47,.5,119,1640,.013,.38);a.particles(.16,1.34,77,.31,'ice')
        a.breath(.27,1.42,.34,121,True)
        room,wet=2.75,.46
    a.finish(key,room,wet)

if __name__=='__main__':
    for name in LENGTHS:render(name)
