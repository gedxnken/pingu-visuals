from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont as inst
from fontTools import subset
import os
U=list(range(32,127))+list(range(0xA0,0x180))+[0x218,0x219,0x21A,0x21B,0x1E9E,0x2013,0x2014,0x2018,0x2019,0x201A,0x201C,0x201D,0x201E,0x2022,0x2026,0x2039,0x203A,0x20AC,0x2122,0x2190,0x2191,0x2192,0x2193,0x2212,0x221E,0x2260,0x2264,0x2265]
O='../gs/src/main/resources/assets/gedxnkenstyles/fonts'; os.makedirs(O,exist_ok=True)
for n,ax in dict(inter=dict(wght=600,opsz=14),nunito=dict(wght=800),rubik=dict(wght=500),poppins=None,jetbrains=dict(wght=700),lexend=dict(wght=500),barlow=None,fredoka=dict(wght=500,wdth=100),silkscreen=None,pixelify=dict(wght=400),vt323=None,jersey=None,oxanium=dict(wght=600),chakra=None,rajdhani=None,bebas=None,bungee=None,caveat=dict(wght=700)).items():
    f=TTFont(n+'.ttf')
    if ax: f=inst(f,ax)
    o=subset.Options(); o.layout_features=[]; o.hinting=False; o.name_IDs=[0,1,2,3,4,5,6,13,14]; o.notdef_outline=True
    s=subset.Subsetter(o); s.populate(unicodes=U); s.subset(f); f.save(f'{O}/{n}.ttf')
    g=f.getGlyphSet(); from_=__import__('fontTools.pens.recordingPen',fromlist=['x']); P=from_.DecomposingRecordingPen(g); [g[f.getBestCmap()[ord(q)]].draw(P) for q in 'HEFLTn']; import math; V=[int(round(v)) for _,a in P.value for p in a for v in p]; os2=f['OS/2']; print(n,'raster',math.gcd(*V)); h=f['hmtx']; c=f.getBestCmap(); u=f['head'].unitsPerEm; k=7/(max(os2.sCapHeight,1)/u)
    print(n,os.path.getsize(f'{O}/{n}.ttf'),'cap',os2.sCapHeight/u,'x',round(os2.sxHeight/max(1,os2.sCapHeight)*7,1),{ch:round(h[c[ord(ch)]][0]/u*k,1) for ch in 'aneostmwMWilrft0A'})

# Reservierte Schriftnamen: unverändert mitliefern
import shutil
for n in ['pressstart','orbitron','audiowide','russo']: shutil.copy(n+'.ttf',f'{O}/{n}.ttf')
