"""Malt assets/gedxnkenstyles/textures/wings.png: oben 32 Felder (64x256) mit Federn und Licht, unten vier Materialien (512x512)."""
import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter, zoom
import sys
R=np.random.default_rng(7); S=4
def noise(h,w,ch,cw,seed):
    r=np.random.default_rng(seed); g=r.random((ch+3,cw+3)); y=np.linspace(0,ch,h)+1; x=np.linspace(0,cw,w)+1
    from scipy.ndimage import map_coordinates
    return map_coordinates(g,np.meshgrid(y,x,indexing='ij'),order=3,mode='nearest').clip(0,1)
def down(a): h,w=a.shape; return a.reshape(h//S,S,w//S,S).mean((1,3))
atlas=np.zeros((2304,2048,4)); 
def put(i,lum,al): 
    al=down(al*1.0); l=down(lum); atlas[0:256,i*64:i*64+64,:3]=l[...,None]; atlas[0:256,i*64:i*64+64,3]=al
H,W=256*S,64*S
yy,xx=np.meshgrid((np.arange(H)+.5)/H,(np.arange(W)+.5)/W,indexing='ij')
def feather(i,seed,tip,ragged=1.0,barb=1.0):
    # s: 0 Kiel unten (y=1) bis 1 Spitze; x -1..1, links die schmale Vorderkante
    s=1-yy; sm=(s-.015)/.97; x=(xx-.42)/.40
    r=np.random.default_rng(seed)
    bend=.05*np.sin(s*2.2+r.random()*2); x=x-bend
    side=np.where(x<0,-1,1); ax=np.abs(x)
    def prof(t):
        t=t.clip(0,1); start=np.minimum(1,.30+t*3.2)
        if tip=='round': e=np.where(t<.70,1,np.sqrt(np.maximum(0,1-((t-.70)/.30)**2.3)))
        elif tip=='point': e=np.where(t<.45,1,1-((t-.45)/.55)**1.9)
        else: e=np.where(t<.25,1,(1-((t-.25)/.75))**.8)
        return start*e
    # Äste laufen schräg zur Spitze: gleiche Farbe entlang q
    q=sm-ax*np.where(side<0,.10,.16)
    n1=np.interp(q,np.linspace(-.3,1,150),r.random(150)); n2=np.interp(q,np.linspace(-.3,1,64),r.random(64)); n3=np.interp(q,np.linspace(-.3,1,18),r.random(18))
    wide=np.where(side<0,.62,1.0)*prof(sm-ax*.05)
    edge=wide*(1-ragged*(.075*n1+.05*n2))
    # einzelne Spalten am Rand
    for k in range(int(3*ragged+.5)):
        q0=r.uniform(.25,.85); sd=r.choice([-1,1]); depth=r.uniform(.35,.62)
        cut=(side==sd)&(np.abs(q-q0)<.012*((ax-depth)/.5).clip(0,1))
        edge=np.where(cut,0,edge)
    al=((edge-ax)*26+.5).clip(0,1)*(sm>0)*(sm<1)
    lum=.93-.11*barb*(n1-.5)-.06*barb*(n2-.5)-.05*(n3-.5)
    lum-=np.where(side>0,.03+.07*ax,.0)                       # breite Fahne liegt im Schatten
    lum+=np.where(side<0,.05,0)
    lum-=.16*np.exp(-((edge-ax)/.10).clip(0,9)**2)*np.where(side>0,1,.35)   # Rand
    lum-=.16*np.exp(-(ax/.12)**2)                              # Rille am Kiel
    lum*=.82+.18*np.minimum(1,sm*2.6)                          # verdeckter Ansatz
    kw=.055*(1-sm*.85).clip(0,1); shaft=np.exp(-(x/np.maximum(kw,.004))**4)*(sm<.93)
    lum=lum*(1-shaft)+shaft*(1.0-.12*(x>0))
    al=np.maximum(al,shaft*(sm>0)*(sm<.9))
    put(i,lum.clip(0,1),al)
for i in range(6): feather(i,20+i,'round',.8+.12*i)
for i in range(4): feather(6+i,60+i,'point',.8+.15*i)
def fluff(i,seed):
    # Daune: viele feine weiche Strähnen
    al=np.zeros((H,W)); lum=np.zeros((H,W)); r=np.random.default_rng(seed); s=1-yy
    n=np.interp((np.arctan2(xx-.5,(s+.12)*1.0)),np.linspace(-.8,.8,90),r.random(90))
    n2=np.interp((np.arctan2(xx-.5,(s+.12)*1.0)),np.linspace(-.8,.8,30),r.random(30))
    rad=np.sqrt(((xx-.5)/.46)**2*(1)+((s-.42)/.52)**2)
    al=((.86+.16*n-rad)*14).clip(0,1); lum=.90+.10*n-.07*n2+.04*s
    lum-=.12*(1-s)**2+.12*(rad>.75)*(rad-.75)*4
    put(i,lum.clip(0,1),al)
fluff(10,1); fluff(11,2)
# 12 weicher Schatten einer Feder
def small(i,f_l,f_a): put(i,f_l,f_a)
s=1-yy
p=np.minimum(1,.4+s*3)*np.where(s<.7,1,np.sqrt(np.maximum(0,1-((s-.7)/.3)**2)))
m=(np.abs((xx-.5)/.34)<p*.9)*(s>.06)*(s<.94)*1.0
small(12,np.zeros((H,W)),gaussian_filter(m,(14*S/2,5*S/1.6))*.85)
# 13 Lichtpunkt, 14 Strahl, 15 Scheibe, 16 Flamme, 17 weiß
rad=np.sqrt(((xx-.5)*2)**2+((yy-.5)*2)**2)
small(13,np.ones((H,W)),((1-rad).clip(0,1)**2.2*.75+np.exp(-(rad/.13)**2)).clip(0,1)*(rad<1))
a=np.abs(xx-.5)*2; small(14,np.ones((H,W)),(np.exp(-(a/.16)**2)+.42*(1-a).clip(0,1)**2.2).clip(0,1))
small(15,np.ones((H,W)),((.94-rad)*28).clip(0,1))
fl=noise(H,W,14,5,5); xw=(xx-.5)+.10*(noise(H,W,7,2,6)-.5)*s*2
wd=.40*(1-s)**.7*np.minimum(1,.45+s*4); small(16,np.ones((H,W)),(1-(np.abs(xw)/np.maximum(wd,.01))**1.6).clip(0,1)*(1-s)**.5*(.55+.45*fl)*np.minimum(1,s*14))
small(17,np.ones((H,W)),np.ones((H,W)))
# 18 Klinge: Schliff, Hohlkehle, Kratzer
xb=(xx-.5)/.44; pr=np.minimum(1,.86+s)*np.where(s<.80,1-s*.12,(1-(s-.80)/.20)*.904); al=((pr-np.abs(xb))*30).clip(0,1)*(s>.01)
br=noise(H,W,6,60,8); lum=np.where(xb<0,.97,.74)+.07*(br-.5); bevel=np.abs(xb)/np.maximum(pr,.01)>.62; lum=np.where(bevel,lum*np.where(xb<0,.86,1.24),lum)
fuller=(np.abs(xb)<.13)&(s<.62); lum=np.where(fuller,.56+.16*(xb/.13),lum); lum+=.16*np.exp(-((np.abs(xb)/np.maximum(pr,.01)-.96)/.035)**2)
small(18,lum.clip(0,1),al)
# 19,20 Blatt mit Adern
for k in range(2):
    xb=(xx-.5)/.46; pr=np.sin(np.pi*s.clip(0,1)**.85)**.85*(1+.05*np.sin(s*70+np.abs(xb)*3)); pr=pr*(s<.985)
    al=((pr-np.abs(xb))*24).clip(0,1); q=(s-np.abs(xb)*.30)*11+k*.4; v=np.abs((q%1)-.5)*2; vein=np.exp(-((1-v)/.13)**2)
    lum=.80+.16*noise(H,W,20,8,30+k)-.10*(xb>0)-.22*np.abs(xb)*.6+.13*vein; mid=np.exp(-(xb/.045)**2); lum=lum*(1-mid)+mid; lum-=.16*np.exp(-((np.abs(xb)-.05)/.035)**2)
    st=(np.abs(xx-.5)<.02)&(s<.1); small(19+k,lum.clip(0,1),np.maximum(al,st*1.0))
# 21,22 Blütenblatt mit Kerbe
for k in range(2):
    xb=(xx-.5)/.47; pr=np.minimum(1,.16+s*1.35)**1.1*np.where(s<.72,1,np.sqrt(np.maximum(0,1-((s-.72)/.27)**2.4)))
    notch=(s>.86-.02*k)&(np.abs(xb)<(s-.86+.02*k)*1.1); al=((pr-np.abs(xb))*22).clip(0,1)*~notch
    st=noise(H,W,3,26,40+k); lum=.86+.12*(st-.5)*(1-s*.4)+.10*s-.12*np.abs(xb)*(xb>0); small(21+k,lum.clip(0,1),al)
# ---- Materialien 512x512
N=512
def fbm(seed,o=5,b=4): return sum(noise(N,N,b*2**k,b*2**k,seed+k)*.5**k for k in range(o))/sum(.5**k for k in range(o))
def vor(n,seed):
    from scipy.spatial import cKDTree
    pts=np.random.default_rng(seed).random((n,2))*N; g=np.stack(np.meshgrid(np.arange(N),np.arange(N),indexing='ij'),-1).reshape(-1,2)
    w=np.stack([noise(N,N,14,14,seed+1),noise(N,N,14,14,seed+2)],-1).reshape(-1,2)*22-11
    d,ix=cKDTree(pts).query(g+w,k=2); return d.reshape(N,N,2),ix.reshape(N,N,2)
d,ix=vor(520,3); gap=(d[...,1]-d[...,0]); tone=np.random.default_rng(4).random(520)[ix[...,0]]
d2,_=vor(3600,9); fine=d2[...,1]-d2[...,0]; f=fbm(11)
hide=.90+.20*(f-.5)*1.6-.20*np.exp(-(gap/2.6)**2)-.09*np.exp(-(fine/1.4)**2)+.05*(tone-.5)
r=np.random.default_rng(5)
metal=.90+.10*(gaussian_filter(r.random((N,N)),(0.6,14))-.5)*7+.10*(fbm(21)-.5)
from PIL import ImageDraw
im=Image.new('L',(N*2,N*2),0); dr=ImageDraw.Draw(im)
for k in range(260):
    x,y=r.random(2)*N*2; a=r.normal(0,.5); l=r.uniform(10,90); dr.line((x,y,x+np.cos(a)*l,y+np.sin(a)*l),fill=int(r.uniform(40,170)),width=1)
sc=np.asarray(im.resize((N,N),Image.LANCZOS))/255.; metal+=.30*sc-.12*np.roll(sc,1,0)
d3,ix3=vor(150,31); t3=np.random.default_rng(6).random(150)[ix3[...,0]]; g3=d3[...,1]-d3[...,0]
crystal=.78+.26*(t3-.4)+.20*np.exp(-(g3/2.2)**2)+.10*(fbm(41)-.5)
grain=.92+.10*(gaussian_filter(r.random((N,N)),.9)-.5)*3+.12*(fbm(51)-.5)
for k,t in enumerate([hide,metal,crystal,grain]): atlas[256:768,k*512:k*512+512,:3]=t.clip(0,1)[...,None]; atlas[256:768,k*512:k*512+512,3]=1

st0=lambda x,a,b:(lambda t:t*t*(3-2*t))(((x-a)/(b-a)).clip(0,1))
# ---- 23,24 Pfauenfeder mit losen Ästen und das farbige Auge
r=np.random.default_rng(77); x=(xx-.5)/.48; s=1-yy; ax=np.abs(x)
q=s-ax*.34; line=np.abs(((q*46+np.interp(q,np.linspace(-.5,1,60),r.random(60))*.8)%1)-.5)*2
reach=np.where(s<.74,.34+.62*np.minimum(1,(s/.74)**1.6),np.sqrt(np.maximum(0,1-((s-.74)/.25)**2))*.96)*(.80+.2*np.interp(q,np.linspace(-.5,1,120),r.random(120)))
al=((reach-ax)*18).clip(0,1)*np.maximum((line<.62)*1.0,.85*st0(s,.56,.70)); al=np.maximum(al,(ax<.035)*(s<.9)); small(23,(.72+.26*(1-line)*(s<.6)+.22*(s>=.6)*(.5+.5*line)).clip(0,1)*(1-.0*ax)+.25*np.exp(-(x/.05)**2),al*(s>.01))
ey=(yy-.52)*2; ex=(xx-.5)*2; rr=np.sqrt(ex**2+(ey*(1+.12*ey))**2); heart=np.sqrt((ex*1.05)**2+(ey-.10+.28*np.abs(ex))**2)
C=np.zeros((H,W,4)); 
def ring(m,c): 
    for k in range(3): C[...,k]=C[...,k]*(1-m)+c[k]*m
ring(np.ones((H,W)),(.55,.72,.30)); ring(((.84-rr)*16).clip(0,1),(.80,.56,.22)); ring(((.66-rr)*16).clip(0,1),(.10,.62,.62)); ring(((.60-rr)*7).clip(0,1),(.12,.80,.78)); ring(((.40-heart)*16).clip(0,1),(.07,.08,.36)); ring(((.24-heart)*9).clip(0,1),(.16,.14,.62))
C[...,:3]*=(.88+.24*(line-.5))[...,None]
for k in range(3): atlas[0:256,24*64:25*64,k]=down(C[...,k].clip(0,1))
atlas[0:256,24*64:25*64,3]=down(((.96-rr)*20).clip(0,1))

small(25,np.ones((H,W)),np.exp(-(rad/.42)**2)*(1-rad).clip(0,1))
# ---- 26-29 Teilchen: Stern, Herz, Idol, Blitz (Fläche mit hellerer Mitte und dunklem Rand)
ex=(xx-.5)*2; ey=(yy-.5)*2
def token(i,d,k=1.0):
    """d: Abstand nach innen, 0 am Rand."""
    al=(d*24).clip(0,1); lum=.70+.30*st0(d,.05,.22)-.10*(ey>0)*ey; hl=np.exp(-(((ex+.22)/.30)**2+((ey+.30)/.22)**2)); small(i,(lum+.22*hl).clip(0,1),al)
an=np.arctan2(ex,-ey); rr2=np.hypot(ex,ey); sec=np.pi/5; aa=np.abs(((an+sec)%(2*sec))-sec); R1,R2=.94,.44
px1,py1=0,R1; px2,py2=R2*np.sin(sec),R2*np.cos(sec); qx,qy=rr2*np.sin(aa),rr2*np.cos(aa); nx,ny=py1-py2,px2-px1; n_=np.hypot(nx,ny); token(26,((px1-qx)*nx+(py1-qy)*ny)/n_)
from scipy.ndimage import distance_transform_edt as edt0
def shape(i,pts):
    im=Image.new('L',(W*2,H*2),0); ImageDraw.Draw(im).polygon([((x+1)/2*W*2,(y+1)/2*H*2) for x,y in pts],fill=255); token(i,edt0(np.asarray(im.resize((W,H),Image.BOX))>127,sampling=(2/H,2/W)))
tt=np.linspace(0,2*np.pi,160); shape(27,np.stack([16*np.sin(tt)**3/17.5,-(13*np.cos(tt)-5*np.cos(2*tt)-2*np.cos(3*tt)-np.cos(4*tt)+2.5)/17.5],1))
g=["...gggg...","..gwwwwg..","..wkwwkw..","..wwwwww..","...gyyg...","gyyyyyyyyg",".gyygkyyg.","...gyyg...","...gkkg...","...gyyg...","....gg...."]
pal=dict(g=(.62,.44,.14),y=(.98,.80,.30),w=(.99,.92,.62),k=(.20,.62,.36)); C=np.zeros((H,W,4))
for r_,row in enumerate(g):
    for c_,ch in enumerate(row):
        if ch!='.': C[H*r_//11:H*(r_+1)//11,W*c_//10:W*(c_+1)//10]=(*pal[ch],1)
for k in range(4): atlas[0:256,28*64:29*64,k]=down(C[...,k])
shape(29,[(.18,-.95),(-.55,.12),(-.06,.12),(-.22,.95),(.58,-.20),(.08,-.20),(.42,-.95)])

# ---- gemalte Flügel, je 512x512, u von -0.05 bis 1.45, v von 1.05 (oben) bis -1.05
from scipy.ndimage import distance_transform_edt as edt
P=1024; UU=-.05+1.5*(np.arange(P)+.5)/P; VV=1.05-2.1*(np.arange(P)+.5)/P; U,V=np.meshgrid(UU,VV); SX,SY=1.5/P,2.1/P
def px(pts): return [((u+.05)/1.5*P*2,(1.05-v)/2.1*P*2) for u,v in pts]
def curve(k,closed=True,n=24):
    k=np.array(k,float); N_=len(k); o=[]
    for i in range(N_ if closed else N_-1):
        a,b,c,d=(k[(i-1)%N_],k[i],k[(i+1)%N_],k[(i+2)%N_]) if closed else (k[max(0,i-1)],k[i],k[i+1],k[min(N_-1,i+2)])
        for t in np.linspace(0,1,n,endpoint=False): o.append(.5*(2*b+(c-a)*t+(2*a-5*b+4*c-d)*t*t+(3*b-a-3*c+d)*t**3))
    if not closed: o.append(k[-1])
    return np.array(o)
def mask(poly):
    im=Image.new('L',(P*2,P*2),0); ImageDraw.Draw(im).polygon(px(poly),fill=255); return np.asarray(im.resize((P,P),Image.BOX))/255.
def lines(ls):
    im=Image.new('L',(P*2,P*2),0); dr=ImageDraw.Draw(im)
    for pts,w0,w1 in ls:
        q=px(pts)
        for i in range(len(q)-1):
            w=(w0+(w1-w0)*i/(len(q)-1))/1.5*P*2; dr.line([q[i],q[i+1]],fill=255,width=max(1,int(round(w)))); 
            dr.ellipse([q[i][0]-w/2,q[i][1]-w/2,q[i][0]+w/2,q[i][1]+w/2],fill=255)
    return np.asarray(im.resize((P,P),Image.BOX))/255.
def nz(a,b,sd): return noise(P,P,a,b,sd)
def st(x,a,b): t=((x-a)/(b-a)).clip(0,1); return t*t*(3-2*t)
def panel(i,col,al):
    if col.ndim==2: col=np.repeat(col[...,None],3,2)
    h=lambda a:a.reshape(512,2,512,2).mean((1,3)); a=h(al); Y=256+i//4*512; X=i%4*512
    for k in range(3):
        c=h(col[...,k]*al)/np.maximum(a,1e-3); b=gaussian_filter(c*a,4)/np.maximum(gaussian_filter(a,4),1e-4)
        atlas[Y:Y+512,X:X+512,k]=np.where(a>.03,c,np.where(gaussian_filter(a,4)>1e-3,b,.8)).clip(0,1)
    atlas[Y:Y+512,X:X+512,3]=a
def fan(root,out,i0,i1,n,bend,w0,w1,sp=None):
    """Adern von der Wurzel zu Punkten auf dem Rand."""
    L=[]; T=[]
    for k in range(n):
        e=out[int(i0+(i1-i0)*k/(n-1))%len(out)]; r0=np.array(root); m=(r0+e)/2; d=e-r0; m=m+np.array([-d[1],d[0]])*bend*(1-2*k/(n-1)); c=curve([r0,m,e],False,20); L.append((c,w0,w1)); T.append(e)
    return L,T
def streak(root,f,sd):
    a=np.arctan2(V-root[1],U-root[0]); d=np.hypot(U-root[0],V-root[1]); r=np.random.default_rng(sd).random(f); return np.interp(a,np.linspace(-np.pi,np.pi,f),r),d
def lep(i,wings,edge,scal,spots,tone,seed):
    """Schmetterling: Zellen zwischen den Adern hell, dunkler Rand, der in die Adern hineinläuft; Punkte extra."""
    col=np.zeros((P,P)); al=np.zeros((P,P)); sc=np.zeros((P,P)); sa=np.zeros((P,P))
    for w in wings:
        out=curve(w['out']); m=mask(out); D=edt(m>.5,sampling=(SY,SX)); vl,T=fan(w['root'],out,*w['fan'])
        cell=[(curve(w['cell'],False),.012,.012)] if 'cell' in w else []
        vm=lines(vl+cell); dv=edt(vm<.4,sampling=(SY,SX)); sk,dr=streak(w['root'],700,seed+3); sk2,_=streak(w['root'],160,seed+4)
        e=edge*w.get('edge',1)*(.30+.70*st(dr,.05,.45))*(1+.7*np.exp(-(dv/.024)**2))*(1+.25*(nz(9,9,seed)-.5))
        lum=tone(w,U,V,dr,D,dv); lum=lum*(.90+.20*(sk-.5)+.12*(sk2-.5))*(.80+.26*st(dv,.004,.05))+.05*(nz(220,220,seed+9)-.5)
        lum=lum*st(D,e*.72,e*1.35)*(1-.94*vm)+.05
        if w.get('hair'): h=np.exp(-(dr/.20)**2); lum=lum*(1-.35*h)+h*.35*(.5+.5*sk)
        col=col*(1-m)+lum*m; al=np.maximum(al,m)
        r=np.random.default_rng(seed+5)
        for row,(off,rad,every) in enumerate(spots):
            for k in range(0,len(out),every):
                if not w['fan'][0]-6<=k<=w['fan'][1]+6: continue
                a=out[k]; t=out[(k+2)%len(out)]-out[k-2]; t=t/np.hypot(*t); n_=np.array([-t[1],t[0]]); 
                c=a+n_*off; 
                if m[int((1.05-c[1])/2.1*P)%P,int((c[0]+.05)/1.5*P)%P]<.5: c=a-n_*off
                R_=rad*(.8+.4*r.random()); g=((1-np.sqrt(((U-c[0]))**2+((V-c[1]))**2)/R_)*R_/.004).clip(0,1); sa=np.maximum(sa,g*m)
        for (cu,cv,R_) in w.get('eyes',[]): pass
    panel(i,col.clip(0,1),al); return sa
# Morpho
fore=dict(root=(.0,.05),out=[(0,.09),(.22,.40),(.52,.74),(.86,.96),(1.12,.98),(1.20,.88),(1.12,.68),(1.04,.48),(.96,.28),(.84,.13),(.45,.04),(0,.01)],fan=(70,232,9,.10,.013,.007),cell=[(.40,.42),(.52,.40),(.56,.26),(.46,.16)],hair=1)
hind=dict(root=(.0,-.02),out=[(0,.03),(.40,.06),(.78,.06),(.96,-.06),(1.00,-.24),(.92,-.42),(.80,-.55),(.76,-.72),(.80,-.92),(.72,-.98),(.63,-.84),(.60,-.66),(.44,-.70),(.25,-.62),(.10,-.42),(.02,-.18)],fan=(58,300,9,.10,.012,.006),cell=[(.34,-.10),(.44,-.20),(.38,-.34),(.24,-.34)],hair=1,edge=.9)
sm=lep(4,[hind,fore],.062,0,[(.034,.013,12)],lambda w,U,V,d,D,dv:.62+.42*st(d,.05,.55)-.10*st(d,.8,1.2),1); panel(5,np.ones((P,P)),sm)
# Fee: vier durchscheinende Flügel mit geschwungenen Adern
L4=[dict(root=(0,-.05),out=[(0,-.03),(.22,-.14),(.44,-.30),(.60,-.52),(.60,-.72),(.50,-.86),(.40,-.80),(.26,-.60),(.10,-.32),(.0,-.10)],fan=(60,190,6,.16,.010,.004)),
 dict(root=(0,.04),out=[(0,.09),(.16,.40),(.40,.74),(.68,.96),(.92,1.0),(1.06,.90),(1.08,.72),(.98,.52),(.80,.36),(.62,.22),(.30,.08),(0,.01)],fan=(70,220,8,.18,.012,.004)),
 dict(root=(0,.0),out=[(0,.03),(.30,.07),(.62,.10),(.84,.04),(.90,-.08),(.80,-.18),(.56,-.18),(.28,-.10),(.0,-.03)],fan=(60,160,5,.12,.009,.004))]
col=np.zeros((P,P,3)); al=np.zeros((P,P))
for q_,w in enumerate(L4):
    out=curve(w['out']); m=mask(out); D=edt(m>.5,sampling=(SY,SX)); vl,T=fan(w['root'],out,*w['fan']); extra=[]
    for c,a0,a1 in vl[1:-1]:
        k=int(len(c)*.62); a=c[k]; d_=c[-1]-a; n_=np.array([-d_[1],d_[0]]); extra+= [(curve([a,a+d_*.40+n_*g_*.16,a+d_*.80+n_*g_*.24,a+d_*1.05+n_*g_*.22],False),.006,.002) for g_ in (-1,1)]
    vm=lines(vl+extra); gv=gaussian_filter(vm,5); sk,dr=streak(w['root'],400,91+q_)
    f=np.sin(dr*15+np.arctan2(V,U)*5+3*nz(5,5,95)); a=.26+.30*np.exp(-(D/.055)**2)+.10*sk+.12*gv; a=np.maximum(a,.95*vm); a=np.maximum(a,.95*np.exp(-(D/.010)**2))
    cc=np.stack([.90+.10*np.sin(f*1.5),.86+.12*np.sin(f*1.5+2.1),.92+.08*np.sin(f*1.5+4.2)],-1); cc=cc*(1-vm[...,None])+vm[...,None]; e_=np.exp(-(D/.012)**2)[...,None]; cc=cc*(1-e_)+e_
    al=al*(1-m)+a*m; col=col*(1-m[...,None])+cc*m[...,None]
panel(10,col,al)
# Buntglas: Federform, Zellen in verwandten Farben, Bleiruten
out=curve([(0,.06),(.12,.42),(.34,.78),(.66,.96),(1.0,.96),(1.38,.80),(1.30,.66),(1.22,.52),(1.10,.46),(1.10,.28),(.94,.22),(.92,.02),(.74,-.02),(.70,-.24),(.52,-.26),(.46,-.50),(.30,-.48),(.20,-.66),(.08,-.44),(.0,-.12)]); m=mask(out); D=edt(m>.5,sampling=(SY,SX))
vl,_=fan((0,.05),out,96,430,11,.13,.016,.012); a1=[]
for f_ in (.30,.52,.74): a1.append((curve([np.array(c[int((len(c)-1)*f_*(1+.05*(-1)**k))]) for k,(c,_,_) in enumerate(vl)],False),.012,.012))
arm=curve([(0,.05),(.14,.38),(.36,.68),(.70,.86),(1.04,.86),(1.36,.80)],False); lead=lines(vl+a1+[(arm,.024,.014)]); lead=np.maximum(lead,((.018-D)/.004).clip(0,1))
from scipy.ndimage import label
lb,nn=label((lead<.5)&(m>.5)); r=np.random.default_rng(9); hu=r.random((nn+1,3)); base=.62+.38*hu; base/=base.max(1,keepdims=True); br=.62+.38*r.random(nn+1); dl=edt(lead<.5,sampling=(SY,SX))
cc=base[lb]*(br[lb]*(.78+.26*st(dl,0,.05))+.20*(nz(26,26,121)-.5)+.10*(nz(90,90,122)-.5))[...,None]; rim=np.exp(-((dl-.007)/.004)**2)*(V>-9); cc=cc+.22*rim[...,None]
ld=(.16+.20*gaussian_filter(lead,2)*np.exp(-(gaussian_filter(lead,3)-.9)**2*30))[...,None]*np.ones(3); cc=cc*(1-lead[...,None])+ld*lead[...,None]; panel(12,cc.clip(0,1),m*(.86*(1-lead)+lead))

# Farbe in durchsichtigen Rand ziehen, sonst entstehen dunkle Säume
top=atlas[:256]; L=top[...,0]*top[...,3]; 
for k in range(23):
    a=top[:,k*64:k*64+64,3]; l=top[:,k*64:k*64+64,0]; b=gaussian_filter(l*a,3)/np.maximum(gaussian_filter(a,3),1e-4); near=gaussian_filter(a,3)>1e-3
    top[:,k*64:k*64+64,:3]=np.where(a>.02,l,np.where(near,b,.85))[...,None]
import os
out='/home/claude/w/gs/src/main/resources/assets/gedxnkenstyles/textures/wings.png'; os.makedirs(os.path.dirname(out),exist_ok=True)
A=Image.fromarray((atlas.clip(0,1)*255).round().astype('uint8'),'RGBA'); A.save(out,optimize=True)
bg=Image.new('RGBA',A.size,(40,50,70,255)); bg.alpha_composite(A); bg.convert('RGB').save('/home/claude/w/w_atlas.png'); print(os.path.getsize(out))
