import sys, struct
from PIL import Image, ImageDraw
sys.path.insert(0,'..')
exec(open('../render.py').read().split('for fn in')[0])  # col dict
col.update({'SMOOTH_STONE':(165,165,165),'OCHRE_FROGLIGHT':(250,200,110),'WAXED_WEATHERED_CUT_COPPER':(100,150,120)})
def load(fn):
    f=open(fn,'rb'); nx,nz,ny,np_=struct.unpack('>4i',f.read(16)); pal=[]
    for _ in range(np_):
        l=struct.unpack('>H',f.read(2))[0]; pal.append(f.read(l).decode())
    d=f.read(); return nx,nz,ny,pal,d
def render(fn,out,scale=6,cut=None,view=0):
    nx,nz,ny,pal,d=load(fn)
    def g(i,k,j):
        if i<0 or k<0 or j<0 or i>=nx or k>=nz or j>=ny: return 0
        if cut is not None and j>cut: return 0
        return d[(j*nz+k)*nx+i]
    if view==1:  # rotate 180: flip i,k
        def g2(i,k,j): return g(nx-1-i,nz-1-k,j)
        G=g2
    else: G=g
    s=scale; W=int((nx+nz)*s*0.87)+20; H=int((nx+nz)*s*0.5+ny*s)+20
    im=Image.new('RGB',(W,H),(18,20,26)); dr=ImageDraw.Draw(im)
    ox=nz*s*0.87+10; oy=ny*s+10
    def P(i,k,j): return (ox+(i-k)*s*0.87, oy+(i+k)*s*0.5-j*s)
    for j in range(ny):
        for t in range(nx+nz-2, -1, -1):
            pass
    # painter: draw from back (low i+k) to front, low j to high j
    order=[]
    for j in range(ny):
        for k in range(nz):
            for i in range(nx):
                b=G(i,k,j)
                if b==0: continue
                if G(i,k,j+1) and G(i+1,k,j) and G(i,k+1,j): continue
                order.append((i+k,j,i,k,b))
    order.sort(key=lambda o:(o[0],o[1]))
    for _,j,i,k,b in order:
        name=pal[b]; c=col.get(name,(255,0,255))
        if name=='SNOW': 
            top=[P(i,k,j+0.15),P(i+1,k,j+0.15),P(i+1,k+1,j+0.15),P(i,k+1,j+0.15)]
            dr.polygon(top,fill=c); continue
        h=0.5 if name.endswith('_SLAB') else 1.0
        if name in ('IRON_BARS','CHAIN','ANDESITE_WALL'):
            c=tuple(int(v*0.8) for v in c)
        top=[P(i,k,j+h),P(i+1,k,j+h),P(i+1,k+1,j+h),P(i,k+1,j+h)]
        left=[P(i,k+1,j),P(i+1,k+1,j),P(i+1,k+1,j+h),P(i,k+1,j+h)]
        right=[P(i+1,k,j),P(i+1,k+1,j),P(i+1,k+1,j+h),P(i+1,k,j+h)]
        dr.polygon(left,fill=tuple(int(v*0.72) for v in c)); dr.polygon(right,fill=tuple(int(v*0.86) for v in c)); dr.polygon(top,fill=c)
    im.save(out); print(out, im.size)
if __name__=='__main__':
    fn=sys.argv[1]; out=sys.argv[2]; sc=int(sys.argv[3]) if len(sys.argv)>3 else 6
    cut=int(sys.argv[4]) if len(sys.argv)>4 and sys.argv[4]!='-' else None
    view=int(sys.argv[5]) if len(sys.argv)>5 else 0
    render(fn,out,sc,cut,view)
