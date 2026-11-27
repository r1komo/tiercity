package net.minecraft.world.level.block.state;
public class BlockState { public final String n; public BlockState(String n){this.n=n;} public boolean isAir(){return n.equals("AIR");} public String toString(){return n;} }
