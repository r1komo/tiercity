package com.example.tiercity;
public class Dbg4 { public static void main(String[] a){
  long seed=Walk.seed; CityLayout.Params T=Walk.T; StartComplex.Hall h=StartComplex.hall(T,seed);
  System.out.println("laps "+h.laps+" pitch "+h.pitch+" ytop "+h.ytop);
  for (int y=178;y<=183;y++){ StringBuilder sb=new StringBuilder("y"+y+": ");
    for (int dx=-10;dx<=-2;dx++) sb.append(String.format("%-5s",abbr(Walk.blk(h.shx+dx,y,h.shz))));
    System.out.println(sb); }
}
static String abbr(String s){ return s.length()>4?s.substring(0,4):s; } }
