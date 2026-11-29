package com.example.tiercity;
import java.util.*;
/** 판 표면 높이 차: 층별로 사각형(한 변 n) 안의 최고-최저, 랜드마크 기초 높이 - 둘레 땅 높이. */
public class BaseGap {
  static int stand(CityLayout.Params P,long seed,int k,int x,int z){ var c=CityLayout.column(P,seed,x,z); if(k>=c.layers().length||c.layers()[k]==null) return Integer.MIN_VALUE; var d=c.decor()[k]; return d!=null? d.top+d.pile : c.layers()[k].maxY(); }
  public static void main(String[] a){
    CityLayout.Params P=FacCheck.T; long seed=FacCheck.seed;
    Random r=new Random(1);
    for(int k=0;k<4;k++) for(int n:new int[]{15,41,121}){
      int[] hist=new int[6]; int cnt=0;
      for(int t=0;t<400;t++){
        int x=r.nextInt(4000)-2000, z=r.nextInt(4000)-2000;
        int lo=Integer.MAX_VALUE,hi=Integer.MIN_VALUE; boolean ok=true;
        for(int i=0;i<=4;i++) for(int j=0;j<=4;j++){ var l=CityLayout.baseLayer(P,seed,k,x+n*i/4,z+n*j/4); if(l==null){ok=false;break;} lo=Math.min(lo,l.top()); hi=Math.max(hi,l.top()); }
        if(!ok) continue; cnt++; int d=hi-lo; hist[d<=0?0:d<=1?1:d<=3?2:d<=6?3:d<=12?4:5]++;
      }
      System.out.printf("k%d n%d: n=%d  0:%d 1:%d 2-3:%d 4-6:%d 7-12:%d >12:%d%n",k,n,cnt,hist[0],hist[1],hist[2],hist[3],hist[4],hist[5]);
    }
    // 시설층 랜드마크: 기초와 둘레 땅
    for(int i=-6;i<6;i++) for(int j=-6;j<6;j++){
      var s=FacilityLayout.site(P,seed,2,i,j); if(s==null) continue;
      int mn=Integer.MAX_VALUE,mx=Integer.MIN_VALUE;
      for(int q=0;q<=20;q++){ int[][] pts={{s.x0-2,s.z0+(s.z1-s.z0)*q/20},{s.x1+2,s.z0+(s.z1-s.z0)*q/20},{s.x0+(s.x1-s.x0)*q/20,s.z0-2},{s.x0+(s.x1-s.x0)*q/20,s.z1+2}};
        for(int[] p:pts){ int t=stand(P,seed,2,p[0],p[1]); if(t!=Integer.MIN_VALUE){mn=Math.min(mn,t);mx=Math.max(mx,t);} } }
      System.out.printf("fac type%d base=%d 둘레 땅 %d..%d (기초-최저 %d)%n",s.type,s.base,mn,mx,s.base-1-mn);
    }
    for(int i=-6;i<6;i++) for(int j=-6;j<6;j++){
      var s=Landmarks.site(P,seed,1,i,j); if(s==null) continue;
      int mn=Integer.MAX_VALUE,mx=Integer.MIN_VALUE;
      for(int q=0;q<=20;q++) for(int e=-1;e<=1;e+=2){ int[] w1=s.world(-s.hu+2*s.hu*q/20,e*(s.hv+2)); int[] w2=s.world(e*(s.hu+2),-s.hv+2*s.hv*q/20);
        for(int[] p:new int[][]{w1,w2}){ int t=stand(P,seed,1,p[0],p[1]); if(t!=Integer.MIN_VALUE){mn=Math.min(mn,t);mx=Math.max(mx,t);} } }
      System.out.printf("landmark type%d base=%d 둘레 땅 %d..%d (기초-최저 %d) front=%d%n",s.type,s.base,mn,mx,s.base-1-mn,s.frontY);
    }
  }
}
