package com.itmecasey.arctranslocators.client;

import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.api.ArcEffects;
import com.itmecasey.arceffects.client.ArcEffectsClient;
import com.itmecasey.arctranslocators.Kind;
import com.itmecasey.arctranslocators.ModContent;
import com.itmecasey.arctranslocators.plate.PlateBlockEntity;
import com.itmecasey.arctranslocators.plate.PulsePayload;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

/** The beams this client is drawing: one per link that moved something lately, and dim ones while a Linker is held. */
public final class Beams {
    /** How long a beam stays up after the last pulse; pulses come at most every 8 ticks and at least every 20. */
    private static final int LINGER = 26;
    private static final int PLASMA = 0xA94BFF;
    private static final int LIGHTNING = 0xFFD84A;

    private record Key(BlockPos from, BlockPos to) {
    }

    public static final class Beam {
        final UUID id = UUID.randomUUID();
        public final Vec3 start;
        public final Vec3 end;
        public String what;
        long until;
        boolean active;
        String look = "";

        /** A point on the beam, on the same curve as Arc Effects' bezier path. */
        public Vec3 at(double t) {
            Vec3 d = end.subtract(start);
            double length = d.length();
            Vec3 n = d.normalize();
            Vec3 side = n.cross(Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
            Vec3 lift = new Vec3(0, length * 0.28, 0).add(side.scale(length * 0.16));
            Vec3 p1 = start.lerp(end, 0.3).add(lift);
            Vec3 p2 = start.lerp(end, 0.7).add(lift);
            double s = 1 - t;
            return start.scale(s * s * s).add(p1.scale(3 * s * s * t)).add(p2.scale(3 * s * t * t)).add(end.scale(t * t * t));
        }

        Beam(Vec3 start, Vec3 end) {
            this.start = start;
            this.end = end;
        }
    }

    private static final Map<Key, Beam> BEAMS = new HashMap<>();
    private static final UUID MARK = UUID.randomUUID();
    private static BlockPos marked;
    private static ClientLevel world;
    private static long ticks;

    private Beams() {
    }

    /** The middle of the outward side of a plate. */
    static Vec3 face(BlockPos pos, Direction facing) {
        double out = 5.0 / 16.0;
        return Vec3.atCenterOf(pos).add(facing.getStepX() * out, facing.getStepY() * out, facing.getStepZ() * out);
    }

    static void pulse(PulsePayload pulse) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        if (!(level.getBlockEntity(pulse.from()) instanceof PlateBlockEntity from)
                || !(level.getBlockEntity(pulse.to()) instanceof PlateBlockEntity to)) {
            return;
        }
        Beam beam = beam(from, to);
        beam.what = pulse.what();
        beam.until = ticks + LINGER;
        beam.active = true;
        show(beam, from.kind(), pulse.intensity());
    }

    private static Beam beam(PlateBlockEntity from, PlateBlockEntity to) {
        return BEAMS.computeIfAbsent(new Key(from.getBlockPos(), to.getBlockPos()),
                key -> new Beam(face(key.from(), from.facing()), face(key.to(), to.facing())));
    }

    private static void show(Beam beam, Kind kind, int intensity) {
        int step = beam.active ? intensity / 25 : -1;
        String look = kind + "/" + (kind == Kind.FLUID ? beam.what : "") + "/" + (kind == Kind.POWER ? step : 0) + "/" + beam.active;
        if (look.equals(beam.look)) {
            return;
        }
        beam.look = look;
        ArcEffects.Builder effect = switch (kind) {
            case ITEM -> ArcEffects.beam("bezier", "plasma").color(PLASMA).width(0.6f);
            case FLUID -> ArcEffects.beam("bezier", "water").color(tint(beam.what)).width(0.6f);
            case POWER -> ArcEffects.beam("bezier", "lightning").light(6).color(LIGHTNING).width(0.5f + intensity / 160f).power(intensity / 100f);
        };
        effect.from(Anchor.at(beam.start)).to(Anchor.at(beam.end)).life(0).silent();
        if (!beam.active) {
            effect.strength(0.25f).light(0);
        }
        ArcEffectsClient.show(beam.id, effect);
    }

    private static int tint(String id) {
        if (id == null || id.isEmpty()) {
            return 0x3F76E4;
        }
        Fluid fluid = BuiltInRegistries.FLUID.getValue(Identifier.parse(id));
        return FluidColors.of(fluid);
    }

    /** The beams that are carrying something from this plate right now. */
    static List<Beam> activeFrom(BlockPos pos) {
        List<Beam> out = new ArrayList<>();
        for (Map.Entry<Key, Beam> entry : BEAMS.entrySet()) {
            if (entry.getValue().active && entry.getKey().from().equals(pos)) {
                out.add(entry.getValue());
            }
        }
        return out;
    }

    public static Collection<Beam> all() {
        return BEAMS.values();
    }

    static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level != world) {
            clear();
            world = level;
        }
        if (level == null || mc.player == null) {
            return;
        }
        ticks++;
        BEAMS.values().removeIf(beam -> {
            if (beam.until >= ticks) {
                return false;
            }
            ArcEffectsClient.hide(beam.id);
            return true;
        });
        ItemStack linker = linker(mc.player);
        if (!linker.isEmpty() && ticks % 5 == 0) {
            idle(level, mc.player);
        }
        GlobalPos from = linker.isEmpty() ? null : linker.get(ModContent.FROM);
        BlockPos mark = from != null && from.dimension().equals(level.dimension()) ? from.pos() : null;
        if (mark == null ? marked != null : !mark.equals(marked)) {
            ArcEffectsClient.hide(MARK);
            marked = mark;
            if (mark != null) {
                ArcEffectsClient.show(MARK, ArcEffects.preset("outline_arcs").color(PLASMA).radius(0.75f)
                        .from(Anchor.center(mark)).life(0).silent());
            }
        }
    }

    private static ItemStack linker(LocalPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (held.is(ModContent.items().get("translocator_linker"))) {
                return held;
            }
        }
        return ItemStack.EMPTY;
    }

    private static void idle(ClientLevel level, LocalPlayer player) {
        int cx = player.blockPosition().getX() >> 4;
        int cz = player.blockPosition().getZ() >> 4;
        for (int x = cx - 2; x <= cx + 2; x++) {
            for (int z = cz - 2; z <= cz + 2; z++) {
                for (BlockEntity entity : level.getChunk(x, z).getBlockEntities().values()) {
                    if (!(entity instanceof PlateBlockEntity from) || !from.isImport()) {
                        continue;
                    }
                    for (BlockPos other : from.links()) {
                        if (!from.inRange(other) || !(level.getBlockEntity(other) instanceof PlateBlockEntity to)) {
                            continue;
                        }
                        Beam beam = beam(from, to);
                        if (beam.active && beam.until - ticks > 6) {
                            continue;
                        }
                        beam.active = false;
                        beam.until = ticks + 8;
                        show(beam, from.kind(), 0);
                    }
                }
            }
        }
    }

    private static void clear() {
        BEAMS.values().forEach(beam -> ArcEffectsClient.hide(beam.id));
        BEAMS.clear();
        if (marked != null) {
            ArcEffectsClient.hide(MARK);
            marked = null;
        }
    }
}
