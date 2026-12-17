package com.itmecasey.arctranslocators.plate;

import com.itmecasey.arctranslocators.ModInfo;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
// core-bypass: the payload type BarelyCorePayloads itself takes; it is registered and sent through Core
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * "Something just moved along this link", to the players who can see it. {@code what} is the item or fluid id, and
 * {@code intensity} is 0 to 100: how close the link is to the most it can move.
 */
// core-bypass: the payload type BarelyCorePayloads itself takes; it is registered and sent through Core
public record PulsePayload(BlockPos from, BlockPos to, String what, int intensity) implements CustomPacketPayload {
    public static final Type<PulsePayload> TYPE = new Type<>(net.minecraft.resources.Identifier.fromNamespaceAndPath(ModInfo.ID, "pulse"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PulsePayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, PulsePayload::from, BlockPos.STREAM_CODEC, PulsePayload::to,
            ByteBufCodecs.STRING_UTF8, PulsePayload::what, ByteBufCodecs.VAR_INT, PulsePayload::intensity, PulsePayload::new);

    /** Set by the client half. */
    public static Consumer<PulsePayload> handler = payload -> {
    };

    @Override
    public Type<PulsePayload> type() {
        return TYPE;
    }
}
