package com.example.tiercity;
public class PoleDbg { public static void main(String[] a){
  long seed=0x1234567890ABCDEFL; CityLayout.Params T=Phase1.T; int k=1, found=0; Fixtures.crossarm=new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.IRON_BARS.defaultBlockState(),net.minecraft.world.level.block.Blocks.IRON_BARS.defaultBlockState()};
  for (int x=200;x<800 && found<2;x++) for (int z=-800;z<-200 && found<2;z++){
    CityLayout.Layer l=CityLayout.baseLayer(T,seed,k,x,z); if(l==null) continue;
    DistrictLayout.Decor d=DistrictLayout.decorate(T,seed,k,x,z,l); if(d==null||d.pole!=1) continue; found++;
    System.out.println("pole at "+x+","+z+" arms="+d.poleArms+" top="+d.top+" maxY="+d.maxY);
    CityLayout.Column c=CityLayout.column(T,seed,x,z);
    StringBuilder sb=new StringBuilder();
    for (int y=d.top+1;y<=d.top+Fixtures.POLE_H+1;y++) sb.append(y-d.top).append(':').append(CityLayout.block(seed,c,x,y,z).toString().replace("ANDESITE_WALL","P").replace("AIR","-")).append(' ');
    System.out.println(sb);
  }
}}
