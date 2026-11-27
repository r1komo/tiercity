package net.minecraft.world.level.block;
import net.minecraft.world.level.block.state.BlockState;
public class Block { String n; BlockState s; Block(String n){this.n=n; this.s=new BlockState(n);} public BlockState defaultBlockState(){return s;} }
