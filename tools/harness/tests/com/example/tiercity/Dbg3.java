package com.example.tiercity;
import java.util.*;
public class Dbg3 { public static void main(String[] a){
  long seed=Walk.seed; CityLayout.Params T=Walk.T; StartComplex.Hall h=StartComplex.hall(T,seed); int[] sp=StartComplex.spawnPos(T,seed);
  Walk.JUMP=true; Walk.bfs(sp[0],sp[2],2*sp[1],h.cx-130,h.cz-130,h.cx+130,h.cz+130,(x,z,h2)->false,3000000);
  HashSet<Long> reach=new HashSet<>(); for(long k:Walk.lastSeen){ reach.add(k>>20); }
  for (int i=0;i<h.paths.length;i++){ StartComplex.Seg g=h.paths[i]; StringBuilder sb=new StringBuilder(String.format("seg%d (%.0f,%.0f,%.0f)->(%.0f,%.0f,%.0f): ",i,g.ax-h.cx,g.ay,g.az-h.cz,g.bx-h.cx,g.by,g.bz-h.cz));
    int n=(int)(g.len/3); for(int j=0;j<=n;j++){ double t=j/(double)n; int x=(int)Math.floor(g.ax+(g.bx-g.ax)*t), z=(int)Math.floor(g.az+(g.bz-g.az)*t);
      int best=-1; for(long k:Walk.lastSeen){ long kx=k>>40; long kz=(k>>20)&0xfffffL; if(kz>=0x80000) kz-=0x100000; if(Math.abs(kx-x)<=1&&Math.abs(kz-z)<=1) best=Math.max(best,(int)(k&0xfffff)); }
      double cy=g.ay+(g.by-g.ay)*t; sb.append(String.format("%d/%.0f ",best/2,cy+4)); } System.out.println(sb); }
}}
