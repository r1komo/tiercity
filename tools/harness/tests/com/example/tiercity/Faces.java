package com.example.tiercity;
import java.util.*;
/**
 * 그리기 부담 어림: 정사각 구역의 보이는 블록 면 수(옆 칸이 공기·투명이면 그려지는 면). GPU 꼭짓점 수와 청크 메시 만드는 시간에 비례.
 * 인자: 층,중심x,중심z,반폭[,시드]. 층 판 아랫면 ~ 다음 층 판 아랫면 높이만 센다. 블록 종류별·위아래면/옆면, 16칸 구역당 평균.
 */
public class Faces {
  static boolean opaque(String n){
    if (n.equals("AIR")) return false;
    String u=n.toUpperCase();
    for (String t: new String[]{"GLASS","PANE","SLAB","BARS","FENCE","WALL","STAIRS","CHAIN","LANTERN","LADDER","SNOW","CARPET","RAIL","LAMP","LIGHT","TORCH","BUTTON","LEVER","DOOR","TRAPDOOR","BARREL","CAN","CROSSARM","ANCHOR","SIGN","BED","CABINET","TABLE","CHAIR","PANEL","LEAVES","VINE","FOSSIL","HEAD"})
      if (u.contains(t) && !u.endsWith("_BLOCK") && !u.contains("CONCRETE") ) return false;
    return true;
  }
  public static void main(String[] a){
    int k=Integer.parseInt(a[0]), cx=Integer.parseInt(a[1]), cz=Integer.parseInt(a[2]), h=Integer.parseInt(a[3]);
    long seed=a.length>4?Long.parseLong(a[4]):0x1234567890ABCDEFL;
    CityLayout.Params P=CityLayout.Params.DEFAULT;
    int y0=CityLayout.layerBottom(k), y1=k+1<4?CityLayout.layerBottom(k+1)+1:CityLayout.MIN_Y+CityLayout.HEIGHT-1, ny=y1-y0+1;
    int n=2*h+2;                                         // 둘레 1칸 여유
    String[] names=new String[0]; Map<String,Integer> pal=new HashMap<>();
    short[] v=new short[n*n*ny];
    long t0=System.nanoTime();
    for (int i=0;i<n;i++) for (int j=0;j<n;j++){
      int x=cx-h-1+i, z=cz-h-1+j; CityLayout.Column c=CityLayout.column(P,seed,x,z);
      for (int y=0;y<ny;y++){ String s=CityLayout.block(seed,c,x,y0+y,z).toString();
        Integer id=pal.get(s); if(id==null){id=pal.size();pal.put(s,id);} v[(y*n+j)*n+i]=(short)(int)id; }
    }
    names=new String[pal.size()]; for (Map.Entry<String,Integer> e:pal.entrySet()) names[e.getValue()]=e.getKey();
    boolean[] op=new boolean[names.length], air=new boolean[names.length];
    for (int q=0;q<names.length;q++){ op[q]=opaque(names[q]); air[q]=names[q].equals("AIR"); }
    Map<String,long[]> by=new TreeMap<>();
    long up=0, side=0; Set<Long> secs=new HashSet<>(); Map<Long,Long> perSec=new HashMap<>();
    int[][] d={{1,0,0},{-1,0,0},{0,0,1},{0,0,-1},{0,1,0},{0,-1,0}};
    for (int y=0;y<ny;y++) for (int j=1;j<n-1;j++) for (int i=1;i<n-1;i++){
      int id=v[(y*n+j)*n+i]; if (air[id]) continue;
      secs.add(((long)((cx-h-1+i)>>4)<<40)^((long)((cz-h-1+j)>>4)<<20)^((y0+y)>>4));
      for (int f=0;f<6;f++){
        int yy=y+d[f][1]; int nb = (yy<0||yy>=ny)?0:v[(yy*n+j+d[f][2])*n+i+d[f][0]];
        if (yy<0||yy>=ny) continue;
        if (op[nb]) continue;
        if (nb==id && !op[id]) continue;                 // 같은 유리끼리는 안 그림
        by.computeIfAbsent(names[id],q->new long[2])[f>=4?0:1]++;
        if (f>=4) up++; else side++;
        long key=((long)((cx-h-1+i)>>4)<<40)^((long)((cz-h-1+j)>>4)<<20)^((y0+y)>>4);
        perSec.merge(key,1L,Long::sum);
      }
    }
    double chunks=(2.0*h*2*h)/256.0;
    System.out.printf("%d층 (%d,%d) 반폭 %d, 높이 %d~%d: 면 %d(위아래 %d, 옆 %d), 청크당 %.0f, 블록 있는 16칸 구역 %d(청크당 %.1f), 구역당 면 %.0f, 계산 %.1fs%n",
      k,cx,cz,h,y0,y1,up+side,up,side,(up+side)/chunks,secs.size(),secs.size()/chunks,(up+side)/(double)Math.max(1,secs.size()),(System.nanoTime()-t0)/1e9);
    by.entrySet().stream().sorted((x,y)->Long.compare(y.getValue()[0]+y.getValue()[1],x.getValue()[0]+x.getValue()[1])).limit(14)
      .forEach(e->System.out.printf("  %-28s %8d (위아래 %d)%n",e.getKey(),e.getValue()[0]+e.getValue()[1],e.getValue()[0]));
  }
}
