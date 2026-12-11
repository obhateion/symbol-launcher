"""Symbol sound theme Keys: real key switches and a terminal beep. Earlier themes are in make-v1.py and make-v2.py.
python3 make.py -> wav/THEME-NAME.wav and vib.json ([ms, strength 0..255], starts with a pause)."""
import numpy as np, wave, json
R=48000; rng=np.random.default_rng(11)
def band(x,lo,hi):
    n=len(x); F=np.fft.rfft(x,2*n); f=np.fft.rfftfreq(2*n,1/R); return np.fft.irfft(F/(1+(f/hi)**6)*(1-1/(1+(f/max(lo,1))**6)),2*n)[:n]
def crush(x,hold,bits): # sample and hold plus few bits: the digital dirt
    i=(np.arange(len(x))//hold)*hold; q=2**(bits-1); return np.round(x[i]*q)/q
def env(n,k,att=.0004): t=np.arange(n)/R; return np.minimum(1,t/att)*np.exp(-t/k)
def tick(lo,hi,k): n=int(max(.02,k*8)*R); x=band(rng.normal(0,1,n),lo,hi)*env(n,k,.0001); return x/np.abs(x).max()
def mix(*a): # (signal, level, delay s)
    o=np.zeros(max(len(s)+int(d*R) for s,_,d in a))
    for s,l,d in a: i=int(d*R); o[i:i+len(s)]+=l*s
    return o
def modes(n,fs,ks,ls): # many short, unrelated resonances of thin plastic: no note can be heard in them
    t=np.arange(n)/R; return sum(l*np.sin(2*np.pi*f*rng.uniform(.93,1.07)*t+rng.uniform(0,6.28))*np.exp(-t/(k*rng.uniform(.8,1.2))) for f,k,l in zip(fs,ks,ls))*np.minimum(1,t/.00008)
def keys(f,c): # a real switch, three sounds: the leaf clicks, 9 ms later the cap hits the plate, later the cap comes back up
    big=f<400; n=int(.03*R)
    leaf=mix((tick(3500,12000,.0007),1,0),(modes(n,(4300,6100,8200),(.0016,.0012,.0009),(.5,.5,.35)),.5,0))
    hit=mix((tick(1200,9000,.0017),1,0),(tick(600,3200,.0035),.8,.0003),(modes(n,(1150,1730,2480,3350,4700),(.0040,.0034,.0028,.002,.0015),(.55,.7,.6,.45,.3)),.55,0))
    if big: hit=mix((hit,.8,0),(tick(350,1500,.006),.75,.001),(modes(n,(620,940,1400),(.006,.005,.004),(.5,.6,.5)),.5,.0005),(modes(int(.06*R),(2900,3700,5200),(.012,.010,.008),(.3,.3,.2)),.18,.003)) # space bar and Enter: wider cap, rattling wire
    up=mix((tick(2600,11000,.0009),1,0),(modes(n,(2100,3600,5600),(.002,.0016,.0012),(.5,.5,.4)),.5,0))
    d=.009+rng.uniform(-.002,.003); return mix((leaf,.38,0),(hit/np.abs(hit).max(),1,d),(up/np.abs(up).max(),rng.uniform(.2,.3),d+rng.uniform(.062,.085)+(.02 if big else 0)))
def bell(f,k): n=int(k*8*R); t=np.arange(n)/R; return crush(np.tanh(1.6*np.sin(2*np.pi*f*t))*env(n,k,.001),5,6)
# an event: (time s, level, glitch 0/1, pitch factor, roll count, roll gap s)
def E(t,l=.8,g=0,p=1,n=1,gap=.03): return (t,l,g,p,n,gap)
def grid(bpm,bars): # '.' rest, 'x' hit, 'X' accent, 'o' quiet, 'g' glitch hit, 'r' roll of 4, 'z' fast roll of 6
    s=60/bpm/4; o=[]
    for b,row in enumerate(bars):
        for i,c in enumerate(row):
            t=(b*16+i)*s
            if c in'xXo': o.append(E(t,{'x':.62,'X':1,'o':.3}[c]))
            elif c=='g': o.append(E(t,.9,1))
            elif c in'SE': o.append(E(t,.95,int(c=='E'),.7))
            elif c=='r': o.append(E(t,.6,0,1,4,s/2))
            elif c=='z': o.append(E(t,.5,0,1,6,s/3))
    return o,len(bars)*16*s
T={
 'Keys':dict(v=keys,f=440,kick=10,bpm=132,
  ringtone=['xxxxS.xxx.xxxxS.','xxS.xxxxxx.xE...','xxxxS.xxx.xxxxS.','xxxxxxS.xxxxE...'],
  alarm=['x...x...........','xx..xx..xx......','xxxxS...xxxxS...','xxxxxxxxxxxxE...'],
  notification=[E(0,.7),E(.085,.6),E(.21,1,1,.7)],charging=[E(0,.65),E(.09,.7),E(.2,1,1,.7)],low=[E(0,1,0,.7),E(.2,1,0,.7)],unlock=[E(0,.7),E(.1,1,0,.7)],lock=[E(0,1,0,.7)],tap=[E(0,.8)])}
PEAK=dict(notification=-4,unlock=-9,lock=-9,charging=-7,low=-6,tap=-14,ringtone=-3,alarm=-3)
def render(t,s):
    d=T[t]; ev=d[s]; sec=0
    if s in('ringtone','alarm'): ev,sec=grid(d['bpm'],ev)
    hits=[(a+i*g,l*(.55+.45*i/max(1,n-1)) if n>1 else l,c,p,i) for a,l,c,p,n,g in ev for i in range(n)]
    if t=='Keys' and sec: hits=[(max(0,a+rng.normal(0,.006)),l*rng.uniform(.8,1.1),c,p,i) for a,l,c,p,i in hits] # fingers are never exact
    o=np.zeros(int((max(sec,max(h[0] for h in hits)+.22)+.05)*R))
    for a,l,c,p,i in hits: x=d['v'](d['f']*p,c); x=x/np.abs(x).max()*l; k=int(a*R); x=x[:len(o)-k]; o[k:k+len(x)]+=x
    # terminal bell: the Keys theme answers with one short beep, always the same note
    if t=='Keys' and s in('notification','ringtone','charging'):
        for a,l,c,p,i in hits:
            if c: x=bell(1318.5,.018)*.28; k=int((a+.13)*R); x=x[:len(o)-k]; o[k:k+len(x)]+=x
    if sec: o=o[:int(sec*R)] # exact bars, so it loops in time
    return np.tanh(1.25*o),sec,hits
def space(x,sec): # 25 ms of small-box reflections, a little different left and right
    o=np.stack([x,x],1)
    for c,ds in enumerate(((.0047,.0113,.0191),(.0061,.0137,.0223))):
        for i,q in enumerate(ds): k=int(q*R); o[k:,c]+=x[:-k]*(.16,-.11,.07)[i]
    return o
def vib(hits,base): # the motor cannot follow faster than ~45 ms: closer hits become one longer kick
    g=[]
    for a,l,c,p,i in sorted(hits):
        a=int(a*1000)
        if g and a-(g[-1][0]+g[-1][1])<34: g[-1][1]=min(38,max(g[-1][1],a-g[-1][0]+base//2)); g[-1][2]=max(g[-1][2],l); continue
        g.append([a,int(round(base*(.7+.5*l))),l])
    o=[];p=0
    for a,d,l in g: o+=[(a-p,0),(d,min(255,int(130+125*l)))]; p=a+d
    return o
if __name__=='__main__':
    V={}
    for t in T:
        V[t]={}
        for s in PEAK:
            x,sec,h=render(t,s); x=space(x,sec); x-=x.mean(0); x*=10**(PEAK[s]/20)/np.abs(x).max(); k=int(.004*R); x[-k:]*=np.linspace(1,0,k)[:,None]
            w=wave.open(f'wav/{t}-{s}.wav','wb'); w.setnchannels(2); w.setsampwidth(2); w.setframerate(R); w.writeframes((x*32767).astype('<i2').tobytes()); w.close(); V[t][s]=vib(h,T[t]['kick'])
            m=np.zeros(len(x),bool)
            for a,*_ in h: m[int(a*R):int((a+.04)*R)]=1
            e=(x**2).sum(1); F=np.abs(np.fft.rfft(x[:,0])); f=np.fft.rfftfreq(len(x),1/R); print(f'{t:7}{s:13}{len(x)/R:5.2f}s  energy within 40 ms of an attack {100*e[m].sum()/e.sum():3.0f}%  centroid {int((F*f).sum()/F.sum()):5}  kicks {len(V[t][s])//2}')
    json.dump(V,open('vib.json','w'))
