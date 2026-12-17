package com.itmecasey.arctranslocators.forge.dev;

import com.itmecasey.arctranslocators.ModContent;
import com.itmecasey.arctranslocators.compat.InfoLines;
import com.itmecasey.arctranslocators.script.KubeJsBridge;
import com.itmecasey.arctranslocators.script.TranslocatorApi;
import com.itmecasey.arctranslocators.Names;
import com.itmecasey.arctranslocators.plate.PlateBlock;
import com.itmecasey.arctranslocators.plate.Plate;
import com.itmecasey.arctranslocators.plate.PlateBlockEntity;
import com.itmecasey.arctranslocators.plate.PlateMenu;
import com.itmecasey.barelycore.api.event.BarelyCoreEvents;
import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations;
import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations.Entry;
import com.itmecasey.barelycore.api.storage.BarelyCoreBattery;
import com.itmecasey.barelycore.api.storage.BarelyCoreStorages;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Headless self test: real chests, cauldrons and a test battery on a real server. Prints SELFTEST lines and stops the server. */
public final class SelfTest {
    private static int failures;
    private static Block battery;
    private static BlockEntityType<BatteryEntity> batteryType;

    private SelfTest() {
    }

    public static final class BatteryBlock extends Block implements EntityBlock {
        BatteryBlock(Properties properties) {
            super(properties);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new BatteryEntity(pos, state);
        }
    }

    public static final class BatteryEntity extends BlockEntity {
        final BarelyCoreBattery store = new BarelyCoreBattery(100_000, 100_000, 100_000, () -> {
        });

        BatteryEntity(BlockPos pos, BlockState state) {
            super(batteryType, pos, state);
        }
    }

    private static Block tank;
    private static BlockEntityType<TankEntity> tankType;

    public static final class TankBlock extends Block implements EntityBlock {
        TankBlock(Properties properties) {
            super(properties);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new TankEntity(pos, state);
        }
    }

    public static final class TankEntity extends BlockEntity {
        final com.itmecasey.barelycore.api.storage.BarelyCoreTank store = new com.itmecasey.barelycore.api.storage.BarelyCoreTank(1000, () -> {
        });

        TankEntity(BlockPos pos, BlockState state) {
            super(tankType, pos, state);
        }
    }

    private static Block tank() {
        if (tank == null) {
            tank = new TankBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("arctranslocators", "test_tank"))));
        }
        return tank;
    }

    private static synchronized BlockEntityType<TankEntity> tankType() {
        if (tankType == null) {
            tankType = BarelyCoreRegistrations.blockEntityType(TankEntity::new, tank());
        }
        return tankType;
    }

    private static Block battery() {
        if (battery == null) {
            battery = new BatteryBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("arctranslocators", "test_battery"))));
        }
        return battery;
    }

    private static synchronized BlockEntityType<BatteryEntity> type() {
        if (batteryType == null) {
            batteryType = BarelyCoreRegistrations.blockEntityType(BatteryEntity::new, battery());
        }
        return batteryType;
    }

    public static void install() {
        List<Entry<Block>> blocks = List.of(new Entry<>("arctranslocators", "test_battery", id -> battery()), new Entry<>("arctranslocators", "test_tank", id -> tank()));
        BarelyCoreRegistrations.registerAll(Registries.BLOCK, blocks);
        List<Entry<BlockEntityType<?>>> types = List.of(new Entry<>("arctranslocators", "test_battery", id -> type()), new Entry<>("arctranslocators", "test_tank", id -> tankType()));
        BarelyCoreStorages.exposeFluids(SelfTest::tankType, (entity, side) -> entity.store);
        BarelyCoreRegistrations.registerAll(Registries.BLOCK_ENTITY_TYPE, types);
        BarelyCoreStorages.exposeEnergy(SelfTest::type, (entity, side) -> entity.store);
        BarelyCoreEvents.serverStarted(SelfTest::run);
    }

    private static void check(String name, boolean ok) {
        if (!ok) {
            failures++;
        }
        System.out.println("SELFTEST " + (ok ? "PASS " : "FAIL ") + name);
    }

    private static void run(MinecraftServer server) {
        failures = 0;
        try {
            ServerLevel level = server.overworld();
            level.getChunk(0, 0);
            items(level);
            fluids(level);
            sharedSpace(level);
            modes(level);
            scripting(server, level);
            power(level);
            for (String name : Names.ITEMS) {
                if (!name.equals("test")) {
                    check("recipe " + name, server.getRecipeManager()
                            .byKey(ResourceKey.create(Registries.RECIPE, ModContent.id(name))).isPresent());
                }
            }
        } catch (Throwable t) {
            t.printStackTrace();
            check("self test threw " + t, false);
        }
        System.out.println("SELFTEST DONE failures=" + failures);
        server.halt(false);
    }

    private static Plate plate(ServerLevel level, BlockPos host, String name) {
        BlockPos pos = host.above();
        level.setBlock(pos, ModContent.blocks().get(name.replace("_import", "").replace("_export", "")).defaultBlockState()
                .setValue(PlateBlock.FACING, Direction.DOWN), 3);
        return ((PlateBlockEntity) level.getBlockEntity(pos)).plate(Direction.DOWN);
    }

    private static Container chest(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.BARREL.defaultBlockState(), 3);
        return (Container) level.getBlockEntity(pos);
    }

    private static int count(Container container, Item item) {
        int total = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (container.getItem(i).is(item)) {
                total += container.getItem(i).getCount();
            }
        }
        return total;
    }

    private static void upgrade(Plate plate, int slot, int count) {
        plate.upgrades().setItem(slot, new ItemStack(ModContent.items().get(PlateMenu.UPGRADES.get(slot)), count));
    }

    private static void items(ServerLevel level) {
        BlockPos a = new BlockPos(2, 120, 2);
        BlockPos b = a.east(2);
        Container from = chest(level, a);
        Container to = chest(level, b);
        from.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        from.setItem(1, new ItemStack(Items.COBBLESTONE, 64));
        Plate in = plate(level, a, "item_import_translocator");
        Plate out = plate(level, b, "item_export_translocator");

        in.operate();
        check("no link moves nothing", count(to, Items.COBBLESTONE) == 0);
        check("link", in.link(out) == Plate.LinkResult.LINKED);
        check("link twice", in.link(out) == Plate.LinkResult.EXISTS);
        in.operate();
        check("base moves one item", count(to, Items.COBBLESTONE) == 1 && count(from, Items.COBBLESTONE) == 127);
        upgrade(in, 1, 4);
        in.operate();
        check("capacity 4 moves a stack", count(to, Items.COBBLESTONE) == 65);

        out.setFilter(0, "minecraft:dirt");
        in.operate();
        check("export whitelist blocks other items", count(to, Items.COBBLESTONE) == 65 && count(from, Items.COBBLESTONE) == 63);
        out.toggleBlacklist();
        in.operate();
        check("export blacklist lets them through", count(to, Items.COBBLESTONE) > 65);
        out.setFilter(0, "");
        out.toggleBlacklist();

        from.setItem(5, new ItemStack(Items.DIRT, 8));
        from.setItem(0, ItemStack.EMPTY);
        from.setItem(1, ItemStack.EMPTY);
        in.setFilter(0, "minecraft:cobblestone");
        in.operate();
        check("import whitelist leaves other items", count(from, Items.DIRT) == 8);
        in.setFilter(0, "");

        in.cycleRedstone();
        in.operate();
        check("requires redstone pauses without signal", count(from, Items.DIRT) == 8);
        in.cycleRedstone();
        in.operate();
        check("inverted runs without signal", count(to, Items.DIRT) == 8);
        in.cycleRedstone();

        // range: move a second export out of reach
        BlockPos far = a.east(6);
        Container farBox = chest(level, far);
        Plate farOut = plate(level, far, "item_export_translocator");
        in.unlink(out.ref());
        check("unlink clears both ends", in.links().isEmpty() && out.links().isEmpty());
        in.link(farOut);
        from.setItem(0, new ItemStack(Items.GRAVEL, 16));
        in.operate();
        check("out of range pauses", count(farBox, Items.GRAVEL) == 0 && in.links().size() == 1);
        upgrade(in, 2, 2);
        in.operate();
        check("range upgrades resume", count(farBox, Items.GRAVEL) == 16);

        // one import, two exports, round robin
        in.link(out);
        upgrade(in, 1, 0);
        from.setItem(0, new ItemStack(Items.SAND, 32));
        for (int i = 0; i < 8; i++) {
            in.operate();
        }
        check("round robin feeds both exports", count(farBox, Items.SAND) == 4 && count(to, Items.SAND) == 4);

        // priority: the first link takes everything
        in.cycleArbitration();
        from.clearContent();
        from.setItem(0, new ItemStack(Items.FLINT, 32));
        for (int i = 0; i < 6; i++) {
            in.operate();
        }
        check("priority feeds the first link", count(farBox, Items.FLINT) == 6 && count(to, Items.FLINT) == 0);

        // many to one, priority on the export
        BlockPos c = a.south(2);
        Container second = chest(level, c);
        Plate in2 = plate(level, c, "item_import_translocator");
        check("second import links", in2.link(out) == Plate.LinkResult.LINKED && out.links().size() == 2);
        second.setItem(0, new ItemStack(Items.BRICK, 8));
        upgrade(in2, 2, 2);
        in2.operate();
        check("second import delivers when the first is empty-handed", count(to, Items.BRICK) == 1);

        // saving
        var tag = level.getBlockEntity(in.ref().pos()).saveWithoutMetadata(level.registryAccess());
        check("links are saved", tag.toString().contains("links"));

        // breaking
        level.destroyBlock(in.ref().pos(), true);
        check("breaking removes its links", out.links().size() == 1 && farOut.links().isEmpty());
        // item entities are not queryable this early in a server's life; the plate hands its slots to Containers.dropContents
        check("breaking empties the upgrade slots into the world", in.upgrades().isEmpty());
    }

    /** Two barrels with one block between them: the Import and the Export both live in that block. */
    private static void sharedSpace(ServerLevel level) {
        BlockPos a = new BlockPos(2, 150, 2);
        BlockPos gap = a.east();
        BlockPos b = a.east(2);
        Container from = chest(level, a);
        Container to = chest(level, b);
        from.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        BlockState one = ModContent.blocks().get("item_translocator").defaultBlockState().setValue(PlateBlock.FACING, Direction.WEST);
        level.setBlock(gap, one, 3);
        PlateBlockEntity space = (PlateBlockEntity) level.getBlockEntity(gap);
        space.plate(Direction.WEST).setFilter(8, "minecraft:cobblestone");
        level.setBlock(gap, one.setValue(PlateBlock.SECOND, PlateBlock.Second.ITEM_OFF).setValue(PlateBlock.SECOND_FACING, Direction.EAST), 3);
        check("a second plate joins the space", level.getBlockEntity(gap) == space && space.plates().size() == 2);
        Plate in = space.plate(Direction.WEST);
        check("the first plate keeps its settings", in.filter().get(8).equals("minecraft:cobblestone"));
        Plate out = space.plate(Direction.EAST);
        check("plates in one space link", in.link(out) == Plate.LinkResult.LINKED);
        check("the two plates differ", in.isImport() && out.mode() == PlateBlock.Mode.EXPORT);
        in.operate();
        check("items cross a one-block gap", count(to, Items.COBBLESTONE) == 1);
        var saved = space.saveWithoutMetadata(level.registryAccess()).toString();
        check("both plates are saved", saved.contains("west") && saved.contains("east"));
        level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
        PlateBlock.dropUnsupported(level.getBlockState(gap), level, gap);
        BlockState left = level.getBlockState(gap);
        check("losing one host leaves the other plate", left.is(ModContent.blocks().get("item_translocator"))
                && PlateBlock.faces(left).equals(List.of(Direction.WEST)));
        check("the plate that stays keeps its settings", ((PlateBlockEntity) level.getBlockEntity(gap)).plate(Direction.WEST)
                .filter().get(8).equals("minecraft:cobblestone"));
    }

    /** Off until linked, Import and Export while linked, off again after. */
    private static void modes(ServerLevel level) {
        BlockPos a = new BlockPos(2, 160, 2);
        BlockPos b = a.east(2);
        chest(level, a);
        chest(level, b);
        Plate in = plate(level, a, "item_translocator");
        Plate out = plate(level, b, "item_translocator");
        check("a placed translocator is off", in.mode() == PlateBlock.Mode.OFF && out.mode() == PlateBlock.Mode.OFF);
        upgrade(in, 0, 2);
        in.link(out);
        check("linking makes From the Import", in.mode() == PlateBlock.Mode.IMPORT);
        check("linking makes the target the Export", out.mode() == PlateBlock.Mode.EXPORT);
        check("an Import keeps the upgrades it had while off", in.upgrades().getItem(0).getCount() == 2);
        Container source = (Container) level.getBlockEntity(a);
        Container sink = (Container) level.getBlockEntity(b);
        source.setItem(0, new ItemStack(Items.COAL, 16));
        in.toggleOn();
        in.operate();
        check("switched off moves nothing", count(sink, Items.COAL) == 0 && in.links().size() == 1);
        in.toggleOn();
        out.toggleOn();
        in.operate();
        check("a switched off Export receives nothing", count(sink, Items.COAL) == 0);
        out.toggleOn();
        in.operate();
        check("switched back on moves again", count(sink, Items.COAL) > 0);
        in.unlink(out.ref());
        check("unlinking turns both off", in.mode() == PlateBlock.Mode.OFF && out.mode() == PlateBlock.Mode.OFF);
    }

    /** What scripts and the in-world info mods see. */
    private static void scripting(MinecraftServer server, ServerLevel level) throws Exception {
        BlockPos a = new BlockPos(2, 170, 2);
        BlockPos b = a.east(2);
        Container from = chest(level, a);
        chest(level, b);
        from.setItem(0, new ItemStack(Items.EMERALD, 4));
        Plate in = plate(level, a, "item_translocator");
        Plate out = plate(level, b, "item_translocator");
        TranslocatorApi api = new TranslocatorApi("TEST");
        List<String> seen = new java.util.ArrayList<>();
        for (String name : api.events()) {
            api.on(name, event -> seen.add(event.get("event") + ":" + event.get("kind") + ":" + event.get("what") + ":" + event.get("amount")));
        }
        check("an unknown script event is refused", !api.on("nope", event -> {
        }));
        in.link(out);
        check("scripts hear a link", seen.contains("link:item::0"));
        in.operate();
        check("scripts hear a transfer", seen.contains("transfer:item:minecraft:emerald:1"));
        BlockPos pos = in.ref().pos();
        var views = api.at(pos.getX(), pos.getY(), pos.getZ());
        check("scripts read a translocator", views.size() == 1 && "import".equals(views.get(0).get("mode")) && "item".equals(views.get(0).get("kind")));
        check("scripts read nothing from air", api.at(0, 300, 0).isEmpty());
        check("in-world info has a line per translocator", InfoLines.lines(level.getBlockEntity(pos)).size() == 1);
        api.on("link", event -> {
            throw new IllegalStateException("a broken script");
        });
        in.unlink(out.ref());
        check("scripts hear an unlink", seen.contains("unlink:item::0"));
        in.link(out);
        check("a failing listener does not stop a link", in.links().size() == 1);
        api.clearListeners();
        java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("arctranslocators-kubejs");
        check("the KubeJS helper script is written", KubeJsBridge.writeHelper(dir)
                && java.nio.file.Files.readString(dir.resolve("kubejs/startup_scripts/arctranslocators.js")).contains("global.ArcTranslocators"));
    }

    private static void fluids(ServerLevel level) {
        BlockPos a = new BlockPos(2, 130, 2);
        BlockPos b = a.east(2);
        level.setBlock(a, tank().defaultBlockState(), 3);
        level.setBlock(b, tank().defaultBlockState(), 3);
        var source = ((TankEntity) level.getBlockEntity(a)).store;
        var sink = ((TankEntity) level.getBlockEntity(b)).store;
        source.set(new com.itmecasey.barelycore.api.compat.BarelyCoreFluidStack(net.minecraft.world.level.material.Fluids.WATER,
                net.minecraft.core.component.DataComponentPatch.EMPTY, 1000));
        Plate in = plate(level, a, "fluid_import_translocator");
        Plate out = plate(level, b, "fluid_export_translocator");
        in.link(out);
        upgrade(in, 1, 1);
        out.setFilter(0, "minecraft:lava");
        in.operate();
        check("fluid whitelist leaves water", source.getStack(0).amount() == 1000);
        out.setFilter(0, "");
        in.operate();
        check("fluid leaves the source", source.getStack(0).isEmpty());
        check("fluid arrives", sink.getStack(0).amount() == 1000);
    }

    private static void power(ServerLevel level) {
        BlockPos a = new BlockPos(2, 140, 2);
        BlockPos b = a.east(2);
        level.setBlock(a, battery().defaultBlockState(), 3);
        level.setBlock(b, battery().defaultBlockState(), 3);
        BarelyCoreBattery source = ((BatteryEntity) level.getBlockEntity(a)).store;
        BarelyCoreBattery sink = ((BatteryEntity) level.getBlockEntity(b)).store;
        source.set(100_000);
        Plate in = plate(level, a, "power_import_translocator");
        Plate out = plate(level, b, "power_export_translocator");
        in.link(out);
        in.operate();
        check("base power is 250 FE a tick", sink.amount() == 250 && source.amount() == 99_750);
        upgrade(in, 0, 4);
        upgrade(in, 1, 1);
        in.operate();
        check("speed 4 capacity 1 is 16k FE a tick", sink.amount() == 16_250);
    }
}
