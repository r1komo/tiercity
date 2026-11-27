package com.example.tiercity;
public class HallSpeed { public static void main(String[] a){ long seed=Walk.seed; CityLayout.Params T=Walk.T;
  StartComplex.hall(T,seed); long t0=System.nanoTime(); int ch=0;
  for(int cx=0;cx<8;cx++) for(int cz=0;cz<8;cz++){ ch++; for(int lx=0;lx<16;lx++) for(int lz=0;lz<16;lz++){ int x=150+cx*16+lx, z=-100+cz*16+lz;
    CityLayout.Column c=CityLayout.column(T,seed,x,z); if(c.hall()!=null) for(int y=StartComplex.minY();y<=StartComplex.maxY(c.hall());y++) StartComplex.block(seed,c.hall(),x,y,z);}}
  System.out.printf("hall chunk %.2fms%n",(System.nanoTime()-t0)/1e6/ch); } }
