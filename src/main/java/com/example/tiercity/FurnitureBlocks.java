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
import net.minecraft.world.level.block.state.properties.BedPart;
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

    /** 뼈가 옆 칸으로 이어지는 모양: 없음, 수평, 대각선 위(옆 칸의 한 칸 위), 대각선 아래. */
    public enum BoneSide implements net.minecraft.util.StringRepresentable {
        NONE("none"), SIDE("side"), UP("up"), DOWN("down");
        private final String name;

        BoneSide(String n) { name = n; }

        @Override
        public String getSerializedName() { return name; }
    }

    /**
     * 이어지는 화석 뼈(척추, 다리뼈): 울타리·레일처럼 이웃 뼈와 이어진다. 네 옆(수평 또는 한 칸 위/아래 대각선 45도)과 위아래.
     * 이어지는 상대 = 같은 블록 + joins(뼈 블록, 머리뼈 등). 월드 생성은 FacilityLayout이 같은 규칙으로 상태를 정해 놓는다.
     */
    public static class Bone extends Block {
        public static final EnumProperty<BoneSide> NORTH = EnumProperty.create("north", BoneSide.class),
                SOUTH = EnumProperty.create("south", BoneSide.class), EAST = EnumProperty.create("east", BoneSide.class),
                WEST = EnumProperty.create("west", BoneSide.class);
        public static final net.minecraft.world.level.block.state.properties.BooleanProperty UP = BlockStateProperties.UP, DOWN = BlockStateProperties.DOWN;
        /** 방향 번호(0 남, 1 북, 2 동, 3 서) 순서. */
        public static final java.util.List<EnumProperty<BoneSide>> SIDES = java.util.List.of(SOUTH, NORTH, EAST, WEST);
        private static final Direction[] DIRS = {Direction.SOUTH, Direction.NORTH, Direction.EAST, Direction.WEST};
        private final java.util.function.Predicate<BlockState> joins;
        private final java.util.Map<BlockState, VoxelShape> shapes = new java.util.HashMap<>();

        public Bone(Properties p, double half, java.util.function.Predicate<BlockState> joins) {
            super(p);
            this.joins = joins;
            BlockState d = stateDefinition.any().setValue(UP, false).setValue(DOWN, false);
            for (EnumProperty<BoneSide> e : SIDES) d = d.setValue(e, BoneSide.NONE);
            registerDefaultState(d);
            double a = 8 - half, b = 8 + half;
            for (BlockState st : stateDefinition.getPossibleStates()) {
                VoxelShape sh = Block.box(a, a, a, b, b, b);
                if (st.getValue(UP)) sh = Shapes.or(sh, Block.box(a, 8, a, b, 16, b));
                if (st.getValue(DOWN)) sh = Shapes.or(sh, Block.box(a, 0, a, b, 8, b));
                for (int i = 0; i < 4; i++) {
                    BoneSide k = st.getValue(SIDES.get(i));
                    if (k == BoneSide.NONE) continue;
                    double y0 = k == BoneSide.DOWN ? 0 : a, y1 = k == BoneSide.UP ? 16 : b;
                    sh = Shapes.or(sh, switch (i) {
                        case 0 -> Block.box(a, y0, 8, b, y1, 16);
                        case 1 -> Block.box(a, y0, 0, b, y1, 8);
                        case 2 -> Block.box(8, y0, a, 16, y1, b);
                        default -> Block.box(0, y0, a, 8, y1, b);
                    });
                }
                shapes.put(st, sh);
            }
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(NORTH, SOUTH, EAST, WEST, UP, DOWN); }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) { return shapes.get(s); }

        private boolean conn(BlockState o) { return o.is(this) || joins.test(o); }

        /** 이웃을 보고 이어짐을 정한다(월드 생성의 FacilityLayout.boneMask와 같은 규칙). */
        BlockState connect(BlockState s, LevelReader level, BlockPos pos) {
            boolean up = conn(level.getBlockState(pos.above())), down = conn(level.getBlockState(pos.below()));
            s = s.setValue(UP, up).setValue(DOWN, down);
            for (int i = 0; i < 4; i++) {
                BlockPos n = pos.relative(DIRS[i]);
                BoneSide k = conn(level.getBlockState(n)) ? BoneSide.SIDE
                        : !up && conn(level.getBlockState(n.above())) ? BoneSide.UP
                        : !down && conn(level.getBlockState(n.below())) ? BoneSide.DOWN : BoneSide.NONE;
                s = s.setValue(SIDES.get(i), k);
            }
            return s;
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) { return connect(defaultBlockState(), ctx.getLevel(), ctx.getClickedPos()); }

        @Override
        public BlockState updateShape(BlockState s, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
            return connect(s, level, pos);
        }

        /** 대각선 이웃은 바로 옆이 아니라서 알림을 못 받으므로 직접 다시 맞춘다. */
        private void refreshDiagonals(Level level, BlockPos pos) {
            for (Direction d : DIRS) {
                for (BlockPos q : new BlockPos[]{pos.relative(d).above(), pos.relative(d).below()}) {
                    BlockState o = level.getBlockState(q);
                    if (o.is(this)) {
                        BlockState n = connect(o, level, q);
                        if (n != o) level.setBlock(q, n, 2);
                    }
                }
            }
        }

        @Override
        @SuppressWarnings("deprecation")
        public void onPlace(BlockState s, Level level, BlockPos pos, BlockState old, boolean moved) {
            if (!old.is(this) && !level.isClientSide) refreshDiagonals(level, pos);
        }

        @Override
        @SuppressWarnings("deprecation")
        public void onRemove(BlockState s, Level level, BlockPos pos, BlockState n, boolean moved) {
            super.onRemove(s, level, pos, n, moved);
            if (!n.is(this) && !level.isClientSide) refreshDiagonals(level, pos);
        }
    }

    /** 갈비뼈: 정면(바깥) 쪽으로 굽은 두 가닥. 같은 방향 갈비뼈가 위아래로 있으면 하나의 긴 굽은 뼈로 이어진다. */
    public static class Rib extends Facing {
        public static final net.minecraft.world.level.block.state.properties.BooleanProperty UP = BlockStateProperties.UP, DOWN = BlockStateProperties.DOWN;

        public Rib(Properties p, VoxelShape[] shape) {
            super(p, shape);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(UP, false).setValue(DOWN, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, UP, DOWN); }

        private BlockState connect(BlockState s, LevelReader level, BlockPos pos) {
            BlockState a = level.getBlockState(pos.above()), b = level.getBlockState(pos.below());
            return s.setValue(UP, a.is(this) && a.getValue(FACING) == s.getValue(FACING))
                    .setValue(DOWN, b.is(this) && b.getValue(FACING) == s.getValue(FACING));
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return connect(super.getStateForPlacement(ctx), ctx.getLevel(), ctx.getClickedPos());
        }

        @Override
        public BlockState updateShape(BlockState s, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
            return dir.getAxis() == Direction.Axis.Y ? connect(s, level, pos) : s;
        }
    }

    /**
     * 2층 침대: 머리(HEAD)·발(FOOT) 두 칸 길이 × 아래(LOWER)·위(UPPER) 두 칸 높이 = 네 블록이 침대 하나.
     * 발 칸은 머리 칸에서 정면의 시계 방향(모델에서 동쪽)에 있다. 한 블록이 없어지면 나머지도 사라지고, 아래 머리 칸만 아이템을 떨군다.
     */
    public static class Bunk extends Facing {
        public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
        public static final EnumProperty<BedPart> PART = BlockStateProperties.BED_PART;
        private final VoxelShape[] upper;

        public Bunk(Properties p, VoxelShape[] lower, VoxelShape[] upper) {
            super(p, lower);
            this.upper = upper;
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER).setValue(PART, BedPart.HEAD));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, HALF, PART); }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return s.getValue(HALF) == DoubleBlockHalf.UPPER ? upper[s.getValue(FACING).get2DDataValue()] : super.getShape(s, level, pos, ctx);
        }

        /** 같은 높이의 짝(머리 <-> 발) 쪽 방향. */
        private static Direction toPartner(BlockState s) {
            Direction cw = s.getValue(FACING).getClockWise();
            return s.getValue(PART) == BedPart.HEAD ? cw : cw.getOpposite();
        }

        @Nullable
        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            BlockPos pos = ctx.getClickedPos();
            Level level = ctx.getLevel();
            Direction f = ctx.getHorizontalDirection().getOpposite();
            BlockPos foot = pos.relative(f.getClockWise());
            if (pos.getY() >= level.getMaxBuildHeight() - 1) return null;
            for (BlockPos q : new BlockPos[]{pos.above(), foot, foot.above()}) {
                if (!level.getBlockState(q).canBeReplaced(ctx) || !level.getWorldBorder().isWithinBounds(q)) return null;
            }
            return defaultBlockState().setValue(FACING, f);
        }

        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState s, @Nullable LivingEntity by, ItemStack stack) {
            BlockPos foot = pos.relative(s.getValue(FACING).getClockWise());
            level.setBlock(foot, s.setValue(PART, BedPart.FOOT), 3);
            level.setBlock(pos.above(), s.setValue(HALF, DoubleBlockHalf.UPPER), 3);
            level.setBlock(foot.above(), s.setValue(HALF, DoubleBlockHalf.UPPER).setValue(PART, BedPart.FOOT), 3);
        }

        private boolean partnerOk(BlockState s, BlockState o, boolean vertical) {
            if (!o.is(this) || o.getValue(FACING) != s.getValue(FACING)) return false;
            return vertical ? o.getValue(PART) == s.getValue(PART) && o.getValue(HALF) != s.getValue(HALF)
                    : o.getValue(HALF) == s.getValue(HALF) && o.getValue(PART) != s.getValue(PART);
        }

        @Override
        public BlockState updateShape(BlockState s, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
            DoubleBlockHalf h = s.getValue(HALF);
            if (dir.getAxis() == Direction.Axis.Y && (h == DoubleBlockHalf.LOWER) == (dir == Direction.UP)) {
                return partnerOk(s, other, true) ? s : Blocks.AIR.defaultBlockState();
            }
            if (dir == toPartner(s)) return partnerOk(s, other, false) ? s : Blocks.AIR.defaultBlockState();
            return super.updateShape(s, dir, other, level, pos, otherPos);
        }

        @Override
        public void playerWillDestroy(Level level, BlockPos pos, BlockState s, Player player) {
            if (!level.isClientSide && player.isCreative()) {          // 창의 모드에서는 나머지 칸이 아이템을 떨구지 않게 먼저 지움
                BlockPos head = s.getValue(PART) == BedPart.HEAD ? pos : pos.relative(toPartner(s));
                if (s.getValue(HALF) == DoubleBlockHalf.UPPER) head = head.below();
                BlockPos foot = head.relative(s.getValue(FACING).getClockWise());
                for (BlockPos q : new BlockPos[]{head, head.above(), foot, foot.above()}) {
                    if (!q.equals(pos) && level.getBlockState(q).is(this)) level.setBlock(q, Blocks.AIR.defaultBlockState(), 35);
                }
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
