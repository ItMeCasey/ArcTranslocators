package com.itmecasey.arctranslocators.plate;

import com.itmecasey.arctranslocators.ModContent;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** The plates in one block space: one, or two on different sides. Which they are is in the block state. */
public class PlateBlockEntity extends BlockEntity {
    private final Map<Direction, Plate> plates = new EnumMap<>(Direction.class);

    public PlateBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.plateType(), pos, state);
    }

    /** The plate on that side, or null if there is none. */
    public Plate plate(Direction face) {
        if (!PlateBlock.faces(getBlockState()).contains(face)) {
            return null;
        }
        return plates.computeIfAbsent(face, side -> new Plate(this, side));
    }

    public Collection<Plate> plates() {
        return PlateBlock.faces(getBlockState()).stream().map(this::plate).toList();
    }

    /** The plate a reference points at, or null if it is unloaded or gone. */
    public static Plate find(Level level, PlateRef ref) {
        return level != null && level.isLoaded(ref.pos()) && level.getBlockEntity(ref.pos()) instanceof PlateBlockEntity entity
                ? entity.plate(ref.face()) : null;
    }

    void forget(Direction face) {
        plates.remove(face);
    }

    public void serverTick() {
        for (Plate plate : List.copyOf(plates())) {
            if (plate.isImport()) {
                plate.serverTick();
            }
        }
    }

    public void sync() {
        if (level != null && !level.isClientSide()) {
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level == null || level.isClientSide()) {
            return;
        }
        for (Direction face : PlateBlock.faces(state)) {
            Plate plate = plates.get(face);
            if (plate != null) {
                plate.removed();
            }
        }
        plates.clear();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        for (Plate plate : plates()) {
            plate.save(output.child(plate.facing().getName()));
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        plates.clear();
        for (Direction face : PlateBlock.faces(getBlockState())) {
            plate(face).load(input.childOrEmpty(face.getName()));
        }
    }

    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Forge asks the block entity for this: the items riding its beams are drawn well outside its own space. */
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return new net.minecraft.world.phys.AABB(worldPosition).inflate(9.0);
    }
}
