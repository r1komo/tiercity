package com.example.tiercity;
import java.util.*;
/** 시설층 단면: 첫 번째로 찾은 공장 홀/야적장 철로의 세로 단면을 글자로 찍는다. */
public class FacSec {
  static long seed=FacCheck.seed; static CityLayout.Params T=FacCheck.T; static final int K=2;
  static final Map<String,Character> M=new HashMap<>();
  static { M.put("AIR",' '); M.put("POLISHED_DEEPSLATE",'#'); M.put("WAXED_WEATHERED_CUT_COPPER",'c'); M.put("GRAY_CONCRETE",'g');
    M.put("LIGHT_GRAY_CONCRETE",'l'); M.put("GLASS",'o'); M.put("SMOOTH_STONE",'_'); M.put("POLISHED_ANDESITE",'m'); M.put("CHAIN",'|');
    M.put("OCHRE_FROGLIGHT",'*'); M.put("REDSTONE_LAMP",'x'); M.put("IRON_BARS",'%'); M.put("BLACK_CONCRETE",'b'); M.put("RAIL",'r');
    M.put("TUFF",'t'); M.put("WATER",'~'); M.put("SAND",'s'); M.put("SEA_LANTERN",'@'); M.put("BONE_BLOCK",'Z'); M.put("CALCITE",'k');
    M.put("WHITE_CONCRETE",'W'); M.put("STONE_BRICKS",'n'); M.put("ANDESITE_WALL",'i'); M.put("SNOW",'.'); M.put("SMOOTH_STONE_SLAB",'-'); M.put("POLISHED_ANDESITE_SLAB",'-'); M.put("POLISHED_BLACKSTONE",'w'); M.put("CYAN_TERRACOTTA",'C'); M.put("BROWN_TERRACOTTA",'B'); M.put("GRAY_TERRACOTTA",'G'); }
  static char c(String n){ Character ch=M.get(n); return ch==null?'?':ch; }
  static void section(int xa,int za,int xb,int zb,int y0,int y1){
    int n=Math.max(Math.abs(xb-xa),Math.abs(zb-za));
    for(int y=y1;y>=y0;y--){ StringBuilder sb=new StringBuilder(String.format("%4d ",y));
      for(int i=0;i<=n;i++){ int x=xa+(xb-xa)*i/Math.max(1,n), z=za+(zb-za)*i/Math.max(1,n);
        CityLayout.Column col=CityLayout.column(T,seed,x,z); sb.append(c(CityLayout.block(seed,col,x,y,z).toString())); }
      System.out.println(sb); }
  }
  public static void main(String[] a){
    FacilityLayout.Hall h=null; FacilityLayout.Yard yd=null;
    for(int x=-1500;x<1500&&(h==null||yd==null);x+=7) for(int z=-1500;z<1500&&(h==null||yd==null);z+=7){
      DistrictLayout.Decor d=CityLayout.column(T,seed,x,z).decor()[K]; if(d==null) continue;
      if(h==null&&d.st instanceof FacilityLayout.Hall hh&&hh.wid()<=60&&hh.len()>=40) h=hh;
      if(yd==null&&d.st instanceof FacilityLayout.Yard y) yd=y;
    }
    if(h!=null){
      System.out.printf("홀 (%d,%d)-(%d,%d) 축 %d 높이 %d 바닥 %d 크레인 %d%n",h.x0,h.z0,h.x1,h.z1,h.axis,h.H,h.base,h.crane);
      int mid=h.axis==0?(h.x0+h.crane):(h.z0+h.crane);
      System.out.println("-- 짧은 축 단면(크레인 위치)");
      if(h.axis==0) section(mid,h.z0-2,mid,h.z1+2,h.base-1,h.base+h.H+5); else section(h.x0-2,mid,h.x1+2,mid,h.base-1,h.base+h.H+5);
      System.out.println("-- 긴 축 단면(벽에서 3칸 안쪽, 앞 60칸)");
      if(h.axis==0) section(h.x0-2,h.z0+4,Math.min(h.x1,h.x0+58),h.z0+4,h.base-1,h.base+h.H+5); else section(h.x0+4,h.z0-2,h.x0+4,Math.min(h.z1,h.z0+58),h.base-1,h.base+h.H+5);
    }
    if(yd!=null){
      System.out.printf("야적장 (%d,%d)-(%d,%d) 축 %d 선로 %d%n",yd.x0,yd.z0,yd.x1,yd.z1,yd.axis,yd.nt);
      System.out.println("-- 첫 선로 따라 앞 120칸");
      if(yd.axis==0) section(yd.x0,yd.z0+3,yd.x0+119,yd.z0+3,yd.base-1,yd.base+8); else section(yd.x0+3,yd.z0,yd.x0+3,yd.z0+119,yd.base-1,yd.base+8);
      System.out.println("-- 가로 단면");
      int m=(yd.axis==0?yd.x0:yd.z0)+40;
      if(yd.axis==0) section(m,yd.z0,m,yd.z1,yd.base-1,yd.base+8); else section(yd.x0,m,yd.x1,m,yd.base-1,yd.base+8);
    }
  }
}
