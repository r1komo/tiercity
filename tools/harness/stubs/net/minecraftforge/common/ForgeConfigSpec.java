package net.minecraftforge.common;
public class ForgeConfigSpec {
  public static class IntValue { int v; IntValue(int v){this.v=v;} public Integer get(){return v;} }
  public static class DoubleValue { double v; DoubleValue(double v){this.v=v;} public Double get(){return v;} }
  public static class BooleanValue { boolean v; BooleanValue(boolean v){this.v=v;} public Boolean get(){return v;} }
  public static class Builder {
    public BooleanValue define(String p,boolean d){return new BooleanValue(d);}
    public Builder comment(String... c){return this;}
    public IntValue defineInRange(String p,int d,int mn,int mx){return new IntValue(d);}
    public DoubleValue defineInRange(String p,double d,double mn,double mx){return new DoubleValue(d);}
    public ForgeConfigSpec build(){return new ForgeConfigSpec();}
  }
}
