package com.itmecasey.arctranslocators.client;

import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.api.ArcEffects;
import com.itmecasey.arceffects.client.ArcEffectsClient;
import com.itmecasey.arctranslocators.Kind;
import com.itmecasey.arctranslocators.ModContent;
import com.itmecasey.arctranslocators.plate.Plate;
import com.itmecasey.arctranslocators.plate.PlateBlockEntity;
import com.itmecasey.arctranslocators.plate.PlateRef;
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
import net.minecraft.resources.ResourceLocation;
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
    private static final int LIGHTNING = 0x28D8FF;

    private record Key(PlateRef from, PlateRef to) {
    }

    public static final class Beam {
        final UUID id = UUID.randomUUID();
        public final Vec3 start;
        public final Vec3 end;
        public String what;
        boolean items;
        long until;
        boolean active;
        String look = "";

        /** A point on the beam: a curve that leaves each plate the way it faces and arrives the same way. */
        public Vec3 at(double t) {
            double s = 1 - t;
            return start.scale(s * s * s).add(first.scale(3 * s * s * t)).add(second.scale(3 * s * t * t)).add(end.scale(t * t * t));
        }

        final Vec3 first;
        final Vec3 second;

        Beam(BlockPos from, Direction fromHost, BlockPos to, Direction toHost) {
            start = face(from, fromHost);
            end = face(to, toHost);
            double length = start.distanceTo(end);
            double reach = length < 1.0 ? length * 0.4 : Math.max(0.7, Math.min(2.6, length * 0.4));
            // plates facing the same way, or each other, still get some bow
            Vec3 lift = fromHost.getAxis().isHorizontal() && toHost.getAxis().isHorizontal() ? new Vec3(0, length * 0.16, 0) : Vec3.ZERO;
            first = start.add(Vec3.atLowerCornerOf(fromHost.getOpposite().getNormal()).scale(reach)).add(lift);
            second = end.add(Vec3.atLowerCornerOf(toHost.getOpposite().getNormal()).scale(reach)).add(lift);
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
        double out = 6.0 / 16.0;
        return Vec3.atCenterOf(pos).add(facing.getStepX() * out, facing.getStepY() * out, facing.getStepZ() * out);
    }

    static void pulse(PulsePayload pulse) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Plate from = PlateBlockEntity.find(level, pulse.from());
        Plate to = PlateBlockEntity.find(level, pulse.to());
        if (from == null || to == null) {
            return;
        }
        Beam beam = beam(from, to);
        beam.what = pulse.what();
        beam.until = ticks + LINGER;
        beam.active = true;
        show(beam, from.kind(), pulse.intensity());
    }

    private static Beam beam(Plate from, Plate to) {
        Beam beam = BEAMS.computeIfAbsent(new Key(from.ref(), to.ref()),
                key -> new Beam(key.from().pos(), from.facing(), key.to().pos(), to.facing()));
        beam.items = from.kind() == Kind.ITEM;
        return beam;
    }

    private static void show(Beam beam, Kind kind, int intensity) {
        int step = beam.active ? intensity / 25 : -1;
        String look = kind + "/" + (kind == Kind.FLUID ? beam.what : "") + "/" + (kind == Kind.POWER ? step : 0) + "/" + beam.active;
        if (look.equals(beam.look)) {
            return;
        }
        beam.look = look;
        ArcEffects.Builder effect = switch (kind) {
            case ITEM -> ArcEffects.beam("chain", "plasma").color(PLASMA).width(0.6f);
            case FLUID -> ArcEffects.beam("chain", "water").color(tint(beam.what)).width(0.6f);
            case POWER -> ArcEffects.beam("chain", "lightning").light(6).colors(0x0B4FD0, 0x28C8FF, 0xD8F6FF).arcColors(0x1878FF, 0xD8F6FF).width(0.5f + intensity / 160f).power(intensity / 100f);
        };
        effect.count(CurvedBeams.MARK).from(Anchor.at(beam.start));
        for (int i = 1; i <= 24; i++) {
            effect.to(Anchor.at(beam.at(i / 24.0)));
        }
        effect.life(0).silent();
        if (!beam.active) {
            effect.strength(0.25f).light(0);
        }
        ArcEffectsClient.show(beam.id, effect);
    }

    private static int tint(String id) {
        if (id == null || id.isEmpty()) {
            return 0x3F76E4;
        }
        Fluid fluid = BuiltInRegistries.FLUID.get(ResourceLocation.parse(id));
        return FluidColors.of(fluid);
    }

    /** The beams that are carrying something from this plate right now. */
    static List<Beam> activeFrom(BlockPos pos) {
        List<Beam> out = new ArrayList<>();
        for (Map.Entry<Key, Beam> entry : BEAMS.entrySet()) {
            if (entry.getValue().active && entry.getKey().from().pos().equals(pos)) {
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
                    if (!(entity instanceof PlateBlockEntity space)) {
                        continue;
                    }
                    for (Plate from : space.plates()) {
                    if (!from.isImport()) {
                        continue;
                    }
                    for (PlateRef other : from.links()) {
                        Plate to = PlateBlockEntity.find(level, other);
                        if (to == null || !from.inRange(other)) {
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
