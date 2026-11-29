package com.example.tiercity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/**
 * 잠수함 가구: 2층 침대(위아래 두 칸), 캐비닛·탄약 상자(보관함, 생성 시 잠수함 루트), 탁자, 의자, 조종 패널.
 * 모양·텍스처는 tools/textures/make_furniture.py. 모두 정면(FACING)이 있고, 놓으면 정면이 놓는 사람을 본다.
 */
public final class FurnitureBlocks {
    private FurnitureBlocks() {}

    /** 북쪽(-z)을 정면으로 그린 상자들(픽셀)을 방향별 모양으로. */
    static VoxelShape[] shapes(double[]... boxes) {
        VoxelShape[] out = new VoxelShape[4];
        Direction[] ds = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int i = 0; i < 4; i++) {
            VoxelShape s = Shapes.empty();
            for (double[] b : boxes) {
                double x0 = b[0], z0 = b[2], x1 = b[3], z1 = b[5];
                // 시계 방향 90도씩(위에서 볼 때): 북 → 동 → 남 → 서, 블록 상태 모델의 y 회전과 같음
                double[] r = switch (i) {
                    case 1 -> new double[]{16 - z1, x0, 16 - z0, x1};
                    case 2 -> new double[]{16 - x1, 16 - z1, 16 - x0, 16 - z0};
                    case 3 -> new double[]{z0, 16 - x1, z1, 16 - x0};
                    default -> new double[]{x0, z0, x1, z1};
                };
                s = Shapes.or(s, Block.box(r[0], b[1], r[1], r[2], b[4], r[3]));
            }
            out[ds[i].get2DDataValue()] = s;
        }
        return out;
    }

    /** 정면이 있는 장식 블록. */
    public static class Facing extends HorizontalDirectionalBlock {
        private final VoxelShape[] shape;

        public Facing(Properties p, VoxelShape[] shape) {
            super(p);
            this.shape = shape;
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return shape[s.getValue(FACING).get2DDataValue()];
        }
    }

    /** 축이 있는 화석 뼈(척추, 다리뼈): 축마다 가는 모양. shape = {가로 반폭(픽셀)}. */
    public static class Axial extends net.minecraft.world.level.block.RotatedPillarBlock {
        private final VoxelShape sx, sy, sz;

        public Axial(Properties p, double half) {
            super(p);
            double a = 8 - half, b = 8 + half;
            sx = Block.box(0, a, a, 16, b, b);
            sy = Block.box(a, 0, a, b, 16, b);
            sz = Block.box(a, a, 0, b, b, 16);
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return switch (s.getValue(AXIS)) {
                case X -> sx;
                case Y -> sy;
                default -> sz;
            };
        }
    }

    /** 2층 침대: 아래 칸(HALF lower)과 위 칸(upper). 한쪽이 없어지면 다른 쪽도 사라진다. */
    public static class Bunk extends Facing {
        public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
        private final VoxelShape[] upper;

        public Bunk(Properties p, VoxelShape[] lower, VoxelShape[] upper) {
            super(p, lower);
            this.upper = upper;
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, HALF); }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return s.getValue(HALF) == DoubleBlockHalf.UPPER ? upper[s.getValue(FACING).get2DDataValue()] : super.getShape(s, level, pos, ctx);
        }

        @Nullable
        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            BlockPos pos = ctx.getClickedPos();
            Level level = ctx.getLevel();
            if (pos.getY() >= level.getMaxBuildHeight() - 1 || !level.getBlockState(pos.above()).canBeReplaced(ctx)) return null;
            return super.getStateForPlacement(ctx).setValue(HALF, DoubleBlockHalf.LOWER);
        }

        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState s, @Nullable LivingEntity by, ItemStack stack) {
            level.setBlock(pos.above(), s.setValue(HALF, DoubleBlockHalf.UPPER), 3);
        }

        @Override
        public boolean canSurvive(BlockState s, LevelReader level, BlockPos pos) {
            if (s.getValue(HALF) == DoubleBlockHalf.LOWER) return true;
            BlockState below = level.getBlockState(pos.below());
            return below.is(this) && below.getValue(HALF) == DoubleBlockHalf.LOWER;
        }

        @Override
        public BlockState updateShape(BlockState s, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
            DoubleBlockHalf h = s.getValue(HALF);
            if (dir.getAxis() == Direction.Axis.Y && (h == DoubleBlockHalf.LOWER) == (dir == Direction.UP)) {
                return other.is(this) && other.getValue(HALF) != h ? s : Blocks.AIR.defaultBlockState();
            }
            return super.updateShape(s, dir, other, level, pos, otherPos);
        }

        @Override
        public void playerWillDestroy(Level level, BlockPos pos, BlockState s, Player player) {
            if (!level.isClientSide && player.isCreative() && s.getValue(HALF) == DoubleBlockHalf.UPPER) {
                BlockPos b = pos.below();
                BlockState bs = level.getBlockState(b);
                if (bs.is(this) && bs.getValue(HALF) == DoubleBlockHalf.LOWER) level.setBlock(b, Blocks.AIR.defaultBlockState(), 35);
            }
            super.playerWillDestroy(level, pos, s, player);
        }
    }

    /** 보관함(캐비닛, 탄약 상자): 27칸. 생성기가 루트 테이블을 넣어 둔다. */
    public static class Locker extends BaseEntityBlock {
        public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
        private final VoxelShape[] shape;

        public Locker(Properties p, VoxelShape[] shape) {
            super(p);
            this.shape = shape;
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return shape[s.getValue(FACING).get2DDataValue()];
        }

        @Override
        public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

        @Nullable
        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new LockerBlockEntity(pos, s); }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            if (level.getBlockEntity(pos) instanceof LockerBlockEntity be) {
                player.openMenu(be);
                level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.6F, 0.9F + level.random.nextFloat() * 0.2F);
            }
            return InteractionResult.CONSUME;
        }

        @Override
        @SuppressWarnings("deprecation")
        public void onRemove(BlockState s, Level level, BlockPos pos, BlockState n, boolean moved) {
            if (!s.is(n.getBlock()) && level.getBlockEntity(pos) instanceof LockerBlockEntity be) {
                Containers.dropContents(level, pos, be);
                level.updateNeighbourForOutputSignal(pos, this);
            }
            super.onRemove(s, level, pos, n, moved);
        }
    }

    public static class LockerBlockEntity extends RandomizableContainerBlockEntity {
        private NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);

        public LockerBlockEntity(BlockPos pos, BlockState s) { super(TierCityMod.LOCKER_BE.get(), pos, s); }

        @Override
        protected NonNullList<ItemStack> getItems() { return items; }

        @Override
        protected void setItems(NonNullList<ItemStack> l) { items = l; }

        @Override
        protected Component getDefaultName() { return Component.translatable("container.tiercity.locker"); }

        @Override
        protected AbstractContainerMenu createMenu(int id, Inventory inv) { return ChestMenu.threeRows(id, inv, this); }

        @Override
        public int getContainerSize() { return 27; }

        @Override
        public void load(net.minecraft.nbt.CompoundTag tag) {
            super.load(tag);
            items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
            if (!tryLoadLootTable(tag)) net.minecraft.world.ContainerHelper.loadAllItems(tag, items);
        }

        @Override
        protected void saveAdditional(net.minecraft.nbt.CompoundTag tag) {
            super.saveAdditional(tag);
            if (!trySaveLootTable(tag)) net.minecraft.world.ContainerHelper.saveAllItems(tag, items);
        }
    }
}
