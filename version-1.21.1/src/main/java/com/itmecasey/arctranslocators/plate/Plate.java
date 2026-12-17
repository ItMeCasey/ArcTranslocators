package com.itmecasey.arctranslocators.plate;

import com.itmecasey.arctranslocators.Kind;
import com.itmecasey.arctranslocators.Menus;
import com.itmecasey.arctranslocators.ModContent;
import com.itmecasey.arctranslocators.Rates;
import com.itmecasey.arctranslocators.script.ScriptEvents;
import com.itmecasey.barelycore.api.compat.BarelyCoreEnergyStorage;
import com.itmecasey.barelycore.api.compat.BarelyCoreFluidStack;
import com.itmecasey.barelycore.api.compat.BarelyCoreFluidStorage;
import com.itmecasey.barelycore.api.compat.BarelyCoreItemStorage;
import com.itmecasey.barelycore.api.compat.BarelyCoreTransfers;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;

/**
 * One faceplate; a {@link PlateBlockEntity} holds one or two. An Import plate pulls from its host block into a buffer and pushes the buffer through its links into the
 * host blocks of Export plates; an Export plate only decides what it accepts.
 */
public final class Plate {
    public static final int FILTERS = 9;
    public static final int MAX_LINKS = 32;
    public static final int ROUND_ROBIN = 0;
    public static final int PRIORITY = 1;
    public static final int FIRST_AVAILABLE = 2;

    public enum LinkResult { LINKED, EXISTS, FULL }

    private final SimpleContainer upgrades = new SimpleContainer(3) {
        @Override
        public void setChanged() {
            super.setChanged();
            Plate.this.changed();
        }
    };
    /** The other ends, in priority order. */
    private final List<PlateRef> links = new ArrayList<>();
    private final List<String> filter = new ArrayList<>(Collections.nCopies(FILTERS, ""));
    private boolean blacklist;
    private int redstone;
    private int arbitration = ROUND_ROBIN;

    private final NonNullList<ItemStack> items = NonNullList.withSize(64, ItemStack.EMPTY);
    private BarelyCoreFluidStack fluid = BarelyCoreFluidStack.EMPTY;
    private int energy;

    private int cursor;
    private final Map<PlateRef, Long> served = new HashMap<>();
    private final Map<PlateRef, Long> pulsed = new HashMap<>();

    private final PlateBlockEntity owner;
    private final Direction face;

    Plate(PlateBlockEntity owner, Direction face) {
        this.owner = owner;
        this.face = face;
    }

    public PlateRef ref() {
        return new PlateRef(owner.getBlockPos(), face);
    }

    private Level level() {
        return owner.getLevel();
    }

    private static Plate at(Level level, PlateRef ref) {
        return PlateBlockEntity.find(level, ref);
    }

    public Kind kind() {
        return PlateBlock.kind(owner.getBlockState(), face);
    }

    public boolean isImport() {
        return PlateBlock.mode(owner.getBlockState(), face) == PlateBlock.Mode.IMPORT;
    }

    public Direction facing() {
        return face;
    }

    public SimpleContainer upgrades() {
        return upgrades;
    }

    public List<PlateRef> links() {
        return Collections.unmodifiableList(links);
    }

    public List<String> filter() {
        return Collections.unmodifiableList(filter);
    }

    public boolean blacklist() {
        return blacklist;
    }

    public int redstone() {
        return redstone;
    }

    public int arbitration() {
        return arbitration;
    }

    private int upgrade(int slot) {
        ItemStack stack = upgrades.getItem(slot);
        return stack.is(ModContent.items().get(PlateMenu.UPGRADES.get(slot))) ? stack.getCount() : 0;
    }

    /** Whether a link from this plate to {@code other} is short enough for the Import end's Range upgrades. */
    public boolean inRange(PlateRef other) {
        Plate source = this;
        if (!isImport()) {
            Plate peer = at(level(), other);
            if (peer == null) {
                return true;
            }
            source = peer;
        }
        BlockPos a = owner.getBlockPos();
        BlockPos b = other.pos();
        return Rates.inRange(a.getX() - b.getX(), a.getY() - b.getY(), a.getZ() - b.getZ(), source.upgrade(2));
    }

    public void open(ServerPlayer player) {
        prune();
        owner.sync();
        PlateRef me = ref();
        String name = PlateBlock.item(owner.getBlockState(), face);
        Menus.PLATE.open(player, Component.translatable("block.arctranslocators." + name), me,
                (id, inventory, p) -> new PlateMenu(id, inventory, me));
    }

    public LinkResult link(Plate export) {
        PlateRef other = export.ref();
        PlateRef me = ref();
        if (links.contains(other) && export.links.contains(me)) {
            return LinkResult.EXISTS;
        }
        if ((!links.contains(other) && links.size() >= MAX_LINKS)
                || (!export.links.contains(me) && export.links.size() >= MAX_LINKS)) {
            return LinkResult.FULL;
        }
        if (!links.contains(other)) {
            links.add(other);
        }
        if (!export.links.contains(me)) {
            export.links.add(me);
        }
        setMode(PlateBlock.Mode.IMPORT);
        export.setMode(PlateBlock.Mode.EXPORT);
        event("link", me, other, "", 0);
        owner.sync();
        export.owner.sync();
        return LinkResult.LINKED;
    }

    private void event(String name, PlateRef from, PlateRef to, String what, int amount) {
        ScriptEvents.fire(name, kind().id, xyz(from), xyz(to), what, amount);
    }

    private static int[] xyz(PlateRef ref) {
        return new int[] {ref.pos().getX(), ref.pos().getY(), ref.pos().getZ()};
    }

    public void unlink(PlateRef other) {
        if (links.remove(other)) {
            boolean importing = isImport();
            event("unlink", importing ? ref() : other, importing ? other : ref(), "", 0);
        }
        Plate peer = at(level(), other);
        if (peer != null && peer.links.remove(ref())) {
            peer.refreshMode();
            peer.owner.sync();
        }
        refreshMode();
        owner.sync();
    }

    public PlateBlock.Mode mode() {
        return PlateBlock.mode(owner.getBlockState(), face);
    }

    private void setMode(PlateBlock.Mode mode) {
        if (mode == mode()) {
            return;
        }
        BlockPos pos = owner.getBlockPos();
        if (mode != PlateBlock.Mode.IMPORT) {
            Containers.dropContents(level(), pos, items);
            items.clear();
        }
        // only an Import uses upgrades
        if (mode == PlateBlock.Mode.EXPORT) {
            Containers.dropContents(level(), pos, upgrades);
            upgrades.clearContent();
        }
        level().setBlock(pos, PlateBlock.withMode(owner.getBlockState(), face, mode), Block.UPDATE_ALL);
    }

    /** A plate with no links left is off again. */
    void refreshMode() {
        if (links.isEmpty() && level() != null && !level().isClientSide()) {
            setMode(PlateBlock.Mode.OFF);
        }
    }

    public boolean on() {
        return owner.getBlockState().getValue(PlateBlock.onProperty(owner.getBlockState(), face));
    }

    public void toggleOn() {
        BlockState state = owner.getBlockState();
        level().setBlock(owner.getBlockPos(), state.cycle(PlateBlock.onProperty(state, face)), Block.UPDATE_ALL);
        owner.sync();
    }

    public void raise(int index) {
        if (index > 0 && index < links.size()) {
            Collections.swap(links, index, index - 1);
            sync();
        }
    }

    public void cycleRedstone() {
        redstone = (redstone + 1) % 3;
        sync();
    }

    public void cycleArbitration() {
        arbitration = (arbitration + 1) % 3;
        cursor = 0;
        sync();
    }

    public void toggleBlacklist() {
        blacklist = !blacklist;
        sync();
    }

    public void setFilter(int slot, String id) {
        if (slot >= 0 && slot < FILTERS) {
            filter.set(slot, id);
            sync();
        }
    }

    /** Drops links whose loaded other end is no longer a matching plate that links back. */
    private void prune() {
        if (level() == null) {
            return;
        }
        boolean removed = links.removeIf(other -> {
            if (!level().isLoaded(other.pos())) {
                return false;
            }
            Plate peer = at(level(), other);
            return peer == null || peer.kind() != kind() || peer.isImport() == isImport() || !peer.links.contains(ref());
        });
        if (removed) {
            refreshMode();
            sync();
        }
    }

    private void changed() {
        if (level() != null && !level().isClientSide()) {
            owner.setChanged();
        }
    }

    private void sync() {
        owner.sync();
    }

    private boolean enabled() {
        if (!on()) {
            return false;
        }
        return switch (redstone) {
            case 1 -> level().hasNeighborSignal(owner.getBlockPos());
            case 2 -> !level().hasNeighborSignal(owner.getBlockPos());
            default -> true;
        };
    }

    private boolean passes(String id) {
        boolean empty = true;
        for (String entry : filter) {
            if (!entry.isEmpty()) {
                empty = false;
                if (entry.equals(id)) {
                    return !blacklist;
                }
            }
        }
        return empty || blacklist;
    }

    private static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static String id(Fluid value) {
        return BuiltInRegistries.FLUID.getKey(value).toString();
    }

    private BlockPos host() {
        return owner.getBlockPos().relative(face);
    }

    public void serverTick() {
        if ((level().getGameTime() + Math.floorMod(owner.getBlockPos().asLong(), 20L)) % Rates.interval(kind(), upgrade(0)) != 0) {
            return;
        }
        operate();
    }

    /** One pull and one push. */
    public void operate() {
        if (!(level() instanceof ServerLevel server) || !isImport()) {
            return;
        }
        if (server.getGameTime() % 40 == 0) {
            prune();
        }
        if (!enabled() || !level().isLoaded(host())) {
            return;
        }
        List<Plate> targets = targets();
        if (targets.isEmpty()) {
            return;
        }
        int batch = Rates.batch(kind(), upgrade(0), upgrade(1));
        switch (kind()) {
            case ITEM -> {
                pullItems(targets, batch);
                pushItems(server, targets, batch);
            }
            case FLUID -> {
                pullFluid(targets, batch);
                pushFluid(server, targets, batch);
            }
            case POWER -> {
                pullEnergy(batch);
                pushEnergy(server, targets, batch);
            }
        }
    }

    /** Linked Export plates that can be delivered to right now, in the order this plate's arbitration tries them. */
    private List<Plate> targets() {
        List<Plate> out = new ArrayList<>();
        for (PlateRef other : links) {
            Plate peer = at(level(), other);
            if (peer != null && inRange(other) && !peer.isImport() && peer.kind() == kind() && peer.links.contains(ref())
                    && peer.enabled() && level().isLoaded(peer.host())) {
                out.add(peer);
            }
        }
        if (arbitration == ROUND_ROBIN && out.size() > 1) {
            Collections.rotate(out, -(cursor % out.size()));
        }
        return out;
    }

    private boolean holdsSomething() {
        return switch (kind()) {
            case ITEM -> items.stream().anyMatch(stack -> !stack.isEmpty());
            case FLUID -> !fluid.isEmpty();
            case POWER -> energy > 0;
        };
    }

    /** For an Export plate fed by several Imports: whether it is this Import's turn. */
    private boolean admits(Plate source) {
        if (arbitration == FIRST_AVAILABLE || links.size() < 2) {
            return true;
        }
        for (PlateRef other : links) {
            if (other.equals(source.ref())) {
                if (arbitration == PRIORITY) {
                    return true;
                }
                continue;
            }
            Plate rival = at(level(), other);
            if (rival == null || !rival.isImport() || !rival.holdsSomething() || !rival.enabled() || !rival.inRange(ref())
                    || !rival.offers(this)) {
                continue;
            }
            if (arbitration == PRIORITY) {
                return false;
            }
            long now = level().getGameTime();
            long mine = served.getOrDefault(source.ref(), Long.MIN_VALUE);
            long theirs = served.getOrDefault(other, Long.MIN_VALUE);
            // a rival that has waited longer goes first, unless it has had a second and delivered nothing
            if (theirs < mine && now - mine < 20) {
                return false;
            }
        }
        return true;
    }

    /** Whether anything in this Import's buffer would pass that Export's filter. */
    private boolean offers(Plate export) {
        return switch (kind()) {
            case ITEM -> items.stream().anyMatch(stack -> !stack.isEmpty() && export.passes(id(stack)));
            case FLUID -> !fluid.isEmpty() && export.passes(id(fluid.fluid()));
            case POWER -> energy > 0;
        };
    }

    private void delivered(ServerLevel server, Plate target, String what, int moved, int batch) {
        long now = server.getGameTime();
        target.served.put(ref(), now);
        event("transfer", ref(), target.ref(), what, moved);
        if (arbitration == ROUND_ROBIN) {
            cursor++;
        }
        Long last = pulsed.get(target.ref());
        if (last == null || now - last >= 8) {
            pulsed.put(target.ref(), now);
            int intensity = (int) Math.min(100, moved * 100L / Math.max(1, batch));
            BarelyCorePayloads.sendToTracking(server, owner.getBlockPos(), new PulsePayload(ref(), target.ref(), what, intensity));
        }
        owner.setChanged();
    }

    private boolean wanted(List<Plate> targets, String id) {
        for (Plate target : targets) {
            if (target.passes(id)) {
                return true;
            }
        }
        return false;
    }

    private void pullItems(List<Plate> targets, int batch) {
        int room = Math.min(batch, Rates.buffer(Kind.ITEM, 0) - bufferedItems());
        if (room <= 0) {
            return;
        }
        BarelyCoreItemStorage source = BarelyCoreTransfers.items(level(), host(), facing().getOpposite());
        if (source == null) {
            return;
        }
        for (int slot = 0; slot < source.size() && room > 0; slot++) {
            ItemStack seen = source.extract(slot, room, true);
            if (seen.isEmpty() || !passes(id(seen))) {
                continue;
            }
            // only take what some destination has room for right now
            int fits = 0;
            for (Plate target : targets) {
                if (!target.passes(id(seen))) {
                    continue;
                }
                BarelyCoreItemStorage sink = BarelyCoreTransfers.items(level(), target.host(), target.facing().getOpposite());
                if (sink != null) {
                    fits = Math.max(fits, seen.getCount() - sink.insert(seen.copy(), true).getCount());
                }
            }
            if (fits <= 0) {
                continue;
            }
            ItemStack taken = source.extract(slot, fits, false);
            if (!taken.isEmpty()) {
                room -= taken.getCount();
                buffer(taken);
            }
        }
    }

    private void buffer(ItemStack taken) {
        for (ItemStack stack : items) {
            if (!stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, taken)) {
                int add = Math.min(taken.getCount(), stack.getMaxStackSize() - stack.getCount());
                stack.grow(add);
                taken.shrink(add);
            }
        }
        for (int i = 0; i < items.size() && !taken.isEmpty(); i++) {
            if (items.get(i).isEmpty()) {
                items.set(i, taken.split(taken.getMaxStackSize()));
            }
        }
        if (!taken.isEmpty() && level() != null) {
            Block.popResource(level(), owner.getBlockPos(), taken);
        }
        owner.setChanged();
    }

    private void pushItems(ServerLevel server, List<Plate> targets, int batch) {
        int left = batch;
        for (Plate target : targets) {
            if (left <= 0) {
                break;
            }
            if (!target.admits(this)) {
                continue;
            }
            BarelyCoreItemStorage sink = BarelyCoreTransfers.items(level(), target.host(), target.facing().getOpposite());
            if (sink == null) {
                continue;
            }
            int moved = 0;
            String shown = "";
            for (int i = 0; i < items.size() && left > 0; i++) {
                ItemStack stack = items.get(i);
                if (stack.isEmpty() || !target.passes(id(stack))) {
                    continue;
                }
                int offer = Math.min(left, stack.getCount());
                int accepted = offer - sink.insert(stack.copyWithCount(offer), false).getCount();
                if (accepted > 0) {
                    shown = id(stack);
                    stack.shrink(accepted);
                    moved += accepted;
                    left -= accepted;
                }
            }
            if (moved > 0) {
                delivered(server, target, shown, moved, batch);
            }
        }
    }

    private void pullFluid(List<Plate> targets, int batch) {
        int space = Rates.buffer(Kind.FLUID, upgrade(1)) - fluid.amount();
        int room = Math.min(batch, space);
        if (room <= 0) {
            return;
        }
        BarelyCoreFluidStorage source = BarelyCoreTransfers.fluids(level(), host(), facing().getOpposite());
        if (source == null) {
            return;
        }
        for (int tank = 0; tank < source.size(); tank++) {
            BarelyCoreFluidStack seen = source.getStack(tank);
            if (seen.isEmpty() || !passes(id(seen.fluid())) || !wanted(targets, id(seen.fluid()))) {
                continue;
            }
            if (!fluid.isEmpty() && (fluid.fluid() != seen.fluid() || !fluid.components().equals(seen.components()))) {
                continue;
            }
            // containers that only empty a bucket at a time are asked for a whole bucket when the buffer can hold one
            int ask = room;
            BarelyCoreFluidStack can = source.extract(tank, ask, true);
            if (can.isEmpty() && space >= 1000) {
                ask = 1000;
                can = source.extract(tank, ask, true);
            }
            if (can.isEmpty()) {
                continue;
            }
            BarelyCoreFluidStack taken = source.extract(tank, ask, false);
            if (!taken.isEmpty()) {
                fluid = new BarelyCoreFluidStack(taken.fluid(), taken.components(), fluid.amount() + taken.amount());
                owner.setChanged();
                return;
            }
        }
    }

    private void pushFluid(ServerLevel server, List<Plate> targets, int batch) {
        int left = batch;
        for (Plate target : targets) {
            if (left <= 0 || fluid.isEmpty()) {
                break;
            }
            String id = id(fluid.fluid());
            if (!target.passes(id) || !target.admits(this)) {
                continue;
            }
            BarelyCoreFluidStorage sink = BarelyCoreTransfers.fluids(level(), target.host(), target.facing().getOpposite());
            if (sink == null) {
                continue;
            }
            int accepted = sink.insert(new BarelyCoreFluidStack(fluid.fluid(), fluid.components(), Math.min(left, fluid.amount())), false);
            if (accepted <= 0 && fluid.amount() >= 1000) {
                accepted = sink.insert(new BarelyCoreFluidStack(fluid.fluid(), fluid.components(), 1000), false);
            }
            if (accepted > 0) {
                left -= accepted;
                int rest = fluid.amount() - accepted;
                fluid = rest <= 0 ? BarelyCoreFluidStack.EMPTY : new BarelyCoreFluidStack(fluid.fluid(), fluid.components(), rest);
                delivered(server, target, id, accepted, batch);
            }
        }
    }

    private void pullEnergy(int batch) {
        int room = Math.min(batch, Rates.buffer(Kind.POWER, upgrade(1)) - energy);
        if (room <= 0) {
            return;
        }
        BarelyCoreEnergyStorage source = BarelyCoreTransfers.energy(level(), host(), facing().getOpposite());
        if (source == null) {
            return;
        }
        int taken = source.extract(room, false);
        if (taken > 0) {
            energy += taken;
            owner.setChanged();
        }
    }

    private void pushEnergy(ServerLevel server, List<Plate> targets, int batch) {
        int left = batch;
        for (Plate target : targets) {
            if (left <= 0 || energy <= 0) {
                break;
            }
            if (!target.admits(this)) {
                continue;
            }
            BarelyCoreEnergyStorage sink = BarelyCoreTransfers.energy(level(), target.host(), target.facing().getOpposite());
            if (sink == null) {
                continue;
            }
            int accepted = sink.insert(Math.min(left, energy), false);
            if (accepted > 0) {
                left -= accepted;
                energy -= accepted;
                delivered(server, target, "", accepted, batch);
            }
        }
    }

    public int bufferedItems() {
        int held = 0;
        for (ItemStack stack : items) {
            held += stack.getCount();
        }
        return held;
    }

    /** Drops what this plate holds and forgets it at the other ends of its links. */
    void removed() {
        BlockPos pos = owner.getBlockPos();
        Containers.dropContents(level(), pos, upgrades);
        Containers.dropContents(level(), pos, items);
        items.clear();
        upgrades.clearContent();
        for (PlateRef other : List.copyOf(links)) {
            Plate peer = at(level(), other);
            if (peer != null && peer.links.remove(ref())) {
                // a plate in the same space is handled by whoever is removing this one
                if (!other.pos().equals(pos)) {
                    peer.refreshMode();
                }
                peer.owner.sync();
            }
        }
        links.clear();
    }

    void save(CompoundTag tag, HolderLookup.Provider registries) {
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        PlateRef.CODEC.listOf().encodeStart(ops, List.copyOf(links)).result().ifPresent(value -> tag.put("links", value));
        Codec.STRING.listOf().encodeStart(ops, List.copyOf(filter)).result().ifPresent(value -> tag.put("filter", value));
        tag.putBoolean("blacklist", blacklist);
        tag.putInt("redstone", redstone);
        tag.putInt("arbitration", arbitration);
        tag.put("upgrades", ContainerHelper.saveAllItems(new CompoundTag(), upgrades.getItems(), registries));
        tag.put("buffer", ContainerHelper.saveAllItems(new CompoundTag(), items, registries));
        tag.putInt("energy", energy);
        if (!fluid.isEmpty()) {
            tag.putString("fluid", id(fluid.fluid()));
            tag.putInt("fluid_amount", fluid.amount());
            DataComponentPatch.CODEC.encodeStart(ops, fluid.components()).result().ifPresent(value -> tag.put("fluid_components", value));
        }
    }

    void load(CompoundTag tag, HolderLookup.Provider registries) {
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        links.clear();
        if (tag.contains("links")) {
            PlateRef.CODEC.listOf().parse(ops, tag.get("links")).result().ifPresent(links::addAll);
        }
        List<String> saved = tag.contains("filter") ? Codec.STRING.listOf().parse(ops, tag.get("filter")).result().orElse(List.of()) : List.of();
        for (int i = 0; i < FILTERS; i++) {
            filter.set(i, i < saved.size() ? saved.get(i) : "");
        }
        blacklist = tag.getBoolean("blacklist");
        redstone = tag.getInt("redstone");
        arbitration = tag.contains("arbitration") ? tag.getInt("arbitration") : ROUND_ROBIN;
        upgrades.getItems().clear();
        ContainerHelper.loadAllItems(tag.getCompound("upgrades"), upgrades.getItems(), registries);
        items.clear();
        ContainerHelper.loadAllItems(tag.getCompound("buffer"), items, registries);
        energy = tag.getInt("energy");
        int amount = tag.getInt("fluid_amount");
        fluid = amount <= 0 ? BarelyCoreFluidStack.EMPTY : new BarelyCoreFluidStack(
                BuiltInRegistries.FLUID.get(ResourceLocation.parse(tag.getString("fluid"))),
                tag.contains("fluid_components") ? DataComponentPatch.CODEC.parse(ops, tag.get("fluid_components")).result().orElse(DataComponentPatch.EMPTY) : DataComponentPatch.EMPTY, amount);
    }
}
