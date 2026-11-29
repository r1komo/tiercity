package com.example.tiercity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** 전선 연결점(완목, 벽 연결점): 이어진 상대 연결점 좌표를 기억한다. 전선은 이쪽 끝에서만 그린다. */
public class WireBlockEntity extends BlockEntity {
    private long[] targets = new long[0];
    private AABB renderBox;      // 매 프레임 새로 만들지 않도록 저장

    public WireBlockEntity(BlockPos pos, BlockState state) {
        super(TierCityMod.WIRE_BE.get(), pos, state);
    }

    public long[] targets() { return targets; }

    public void setTargets(long[] t) {
        targets = t == null ? new long[0] : t;
        renderBox = null;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLongArray("Targets", targets);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        targets = tag.getLongArray("Targets");
        renderBox = null;
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public AABB getRenderBoundingBox() {
        if (renderBox != null) return renderBox;
        AABB box = new AABB(worldPosition);
        for (long t : targets) box = box.minmax(new AABB(BlockPos.of(t)));
        // 끊어진 선은 땅까지 늘어질 수 있어 아래로 넉넉히
        return renderBox = box.inflate(3).expandTowards(0, -40, 0);
    }
}
