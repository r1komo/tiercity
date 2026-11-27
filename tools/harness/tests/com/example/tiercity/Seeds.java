package com.example.tiercity;
import java.util.*;
public class Seeds { public static void main(String[] a){
  for (long sd : new long[]{1L, 42L, 987654321L, -5555L, 0x5EEDL}) {
    Walk.seed=sd; Walk.cols.clear();
    StartComplex.Hall h=StartComplex.hall(Walk.T,sd); int[] sp=StartComplex.spawnPos(Walk.T,sd);
    Walk.JUMP=true;
    int[] r=Walk.bfs(sp[0],sp[2],2*sp[1],h.cx-210,h.cz-210,h.cx+210,h.cz+210,(x,z,h2)-> h2>=2*(h.ytop+1) && h2<=2*(h.ytop+2) && Math.max(Math.abs(x-h.shx),Math.abs(z-h.shz))>=8, 3000000);
    System.out.printf("seed %d: 길 배관 %d개, 첫 배관 (%.0f,%.0f) 스폰 %s → %s%n", sd, h.paths.length, h.paths[0].ax-h.cx, h.paths[0].az-h.cz, Arrays.toString(sp), r[0]==1?"성공":"실패 "+Arrays.toString(r));
  }
}}
