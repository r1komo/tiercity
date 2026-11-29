package com.example.tiercity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 조명 전용 블록: 가로등 머리, 투광등, 매달린 공장등, 벽등, 천장 형광등, 기관차 전조등, 수중등, 코어, 활주로등, 바닥등, 사원 벽등, 기둥 등롱. */
public final class LampBlocks {
    private LampBlocks() {}

    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    static final VoxelShape STREET = Shapes.or(Block.box(7, 0, 7, 9, 9, 9), Block.box(2, 9, 3, 14, 13, 13));
    static final VoxelShape FLOOD = Shapes.or(Block.box(6, 0, 6, 10, 4, 10), Block.box(1, 4, 3, 15, 13, 13));
    static final VoxelShape PENDANT = Shapes.or(Block.box(6, 13, 6, 10, 16, 10), Block.box(3, 8, 3, 13, 13, 13), Block.box(6, 5, 6, 10, 8, 10));
    static final VoxelShape CEILING = Block.box(2, 14, 4, 14, 16, 12);
    static final VoxelShape POST = Shapes.or(Block.box(5, 0, 5, 11, 10, 11), Block.box(4, 10, 4, 12, 12, 12), Block.box(7, 12, 7, 9, 14, 9));

    /** 켜짐/꺼짐이 있는 등(LIT). 모양이 null이면 꽉 찬 블록. */
    public static class Switchable extends Block {
        private final VoxelShape shape;

        public Switchable(Properties p, VoxelShape shape) {
            super(p);
            this.shape = shape;
            registerDefaultState(stateDefinition.any().setValue(LIT, true));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(LIT); }

        /** 우클릭으로 켜고 끈다. */
        @Override
        @SuppressWarnings("deprecation")
        public net.minecraft.world.InteractionResult use(BlockState s, net.minecraft.world.level.Level level, BlockPos pos,
                net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
            if (!level.isClientSide) {
                level.setBlock(pos, s.cycle(LIT), 3);
                level.playSound(null, pos, net.minecraft.sounds.SoundEvents.LEVER_CLICK, net.minecraft.sounds.SoundSource.BLOCKS, 0.4F, s.getValue(LIT) ? 0.6F : 0.8F);
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        @SuppressWarnings("deprecation")
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos pos, CollisionContext c) {
            return shape != null ? shape : Shapes.block();
        }
    }

    /** 늘 같은 밝기의 등(모양이 null이면 꽉 찬 블록). */
    public static class Fixed extends Block {
        private final VoxelShape shape;

        public Fixed(Properties p, VoxelShape shape) {
            super(p);
            this.shape = shape;
        }

        @Override
        @SuppressWarnings("deprecation")
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos pos, CollisionContext c) {
            return shape != null ? shape : Shapes.block();
        }
    }
}
