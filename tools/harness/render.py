import sys, os
HB=int(os.environ.get('HB','110'))
from PIL import Image
col={'LIGHT_GRAY_CONCRETE':(176,178,180),'GRAY_CONCRETE':(92,96,100),'BLACK_CONCRETE':(42,44,48),'COBBLESTONE':(120,120,120),
'ANDESITE':(135,135,136),'CRACKED_STONE_BRICKS':(110,110,110),'SMOOTH_STONE':(160,160,160),'ANDESITE_WALL':(135,135,136),
'REDSTONE_LAMP':(90,60,40),'PEARLESCENT_FROGLIGHT':(250,235,240),'SMOOTH_STONE_SLAB':(160,160,160),'SNOW':(245,248,252),'SNOW_BLOCK':(236,242,248),
'RAW_IRON_BLOCK':(170,120,90),'POLISHED_ANDESITE':(132,134,133),'POLISHED_ANDESITE_SLAB':(132,134,133),'COBBLESTONE_SLAB':(120,120,120),'AIR':(20,24,32),'STONE_BRICKS':(122,121,122),'STONE_BRICK_SLAB':(122,121,122),'GLASS':(185,205,215),'IRON_BLOCK':(225,225,225),'OCHRE_FROGLIGHT':(250,215,130),'POLISHED_ANDESITE':(132,134,133),'STONE':(125,125,125),'LIGHT_BLUE_CONCRETE':(60,140,200),'CALCITE':(235,235,228),'WHITE_CONCRETE':(240,240,240),'POLISHED_DEEPSLATE':(70,70,76),'WATER':(50,90,190),'IRON_BARS':(150,150,150),'SEA_LANTERN':(200,230,230),'ORANGE_TERRACOTTA':(200,110,50),'WHITE_TERRACOTTA':(215,190,170),'RED_TERRACOTTA':(160,70,50),'CHAIN':(70,70,80),'WAXED_WEATHERED_CUT_COPPER':(100,150,120)}
for fn in sys.argv[1:]:
    L=open(fn).read().split('\n'); N=int(L[0]); rows=[r.split(' ') for r in L[1:N+1]]
    H=[[int(c.split(':')[1]) for c in r] for r in rows]; B=[[c.split(':')[0] for c in r] for r in rows]
    im=Image.new('RGB',(N,N)); px=im.load()
    for j in range(N):
        for i in range(N):
            c=col.get(B[j][i],(255,0,255)); h=H[j][i]
            if h<0: px[i,j]=(10,12,18); continue
            hl=H[j][i-1] if i>0 and H[j][i-1]>=0 else h; hu=H[j-1][i] if j>0 and H[j-1][i]>=0 else h
            shade=1.0+0.06*((h-hl)+(h-hu)); shade=max(0.55,min(1.45,shade))
            base=int(sys.argv[0:1] and 0) or 0
            hh=0.75+0.45*min(1,max(0,(h-HB)/90.0))
            px[i,j]=tuple(max(0,min(255,int(v*shade*hh))) for v in c)
    out=fn.replace('.txt','.png'); im.resize((N*2,N*2),Image.NEAREST).save(out); print(out)
