package com.itmecasey.arctranslocators.plate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** Which plate: the block space it is in, and the side of that space its host block is on. */
public record PlateRef(BlockPos pos, Direction face) {
    public static final Codec<PlateRef> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(PlateRef::pos),
            Direction.CODEC.fieldOf("face").forGetter(PlateRef::face)).apply(i, PlateRef::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlateRef> STREAM_CODEC = StreamCodec.of(
            (buf, ref) -> {
                buf.writeBlockPos(ref.pos);
                buf.writeByte(ref.face.get3DDataValue());
            },
            buf -> new PlateRef(buf.readBlockPos(), Direction.from3DDataValue(buf.readByte())));
}
