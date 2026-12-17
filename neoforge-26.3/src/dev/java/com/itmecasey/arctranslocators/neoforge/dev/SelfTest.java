package com.itmecasey.arctranslocators.neoforge.dev;

import com.itmecasey.arctranslocators.ModContent;
import com.itmecasey.arctranslocators.Names;
import com.itmecasey.arctranslocators.plate.PlateBlock;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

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
        List<Entry<Block>> blocks = List.of(new Entry<>("arctranslocators", "test_battery", id -> battery()));
        BarelyCoreRegistrations.registerAll(Registries.BLOCK, blocks);
        List<Entry<BlockEntityType<?>>> types = List.of(new Entry<>("arctranslocators", "test_battery", id -> type()));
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

    private static PlateBlockEntity plate(ServerLevel level, BlockPos host, String name) {
        BlockPos pos = host.above();
        level.setBlock(pos, ModContent.blocks().get(name).defaultBlockState().setValue(PlateBlock.FACING, Direction.DOWN), 3);
        return (PlateBlockEntity) level.getBlockEntity(pos);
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

    private static void upgrade(PlateBlockEntity plate, int slot, int count) {
        plate.upgrades().setItem(slot, new ItemStack(ModContent.items().get(PlateMenu.UPGRADES.get(slot)), count));
    }

    private static void items(ServerLevel level) {
        BlockPos a = new BlockPos(2, 120, 2);
        BlockPos b = a.east(2);
        Container from = chest(level, a);
        Container to = chest(level, b);
        from.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        from.setItem(1, new ItemStack(Items.COBBLESTONE, 64));
        PlateBlockEntity in = plate(level, a, "item_import_translocator");
        PlateBlockEntity out = plate(level, b, "item_export_translocator");

        in.operate();
        check("no link moves nothing", count(to, Items.COBBLESTONE) == 0);
        check("link", in.link(out) == PlateBlockEntity.LinkResult.LINKED);
        check("link twice", in.link(out) == PlateBlockEntity.LinkResult.EXISTS);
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
        PlateBlockEntity farOut = plate(level, far, "item_export_translocator");
        in.unlink(out.getBlockPos());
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
        PlateBlockEntity in2 = plate(level, c, "item_import_translocator");
        check("second import links", in2.link(out) == PlateBlockEntity.LinkResult.LINKED && out.links().size() == 2);
        second.setItem(0, new ItemStack(Items.BRICK, 8));
        upgrade(in2, 2, 2);
        in2.operate();
        check("second import delivers when the first is empty-handed", count(to, Items.BRICK) == 1);

        // saving
        var tag = in.saveWithoutMetadata(level.registryAccess());
        check("links are saved", tag.toString().contains("links"));

        // breaking
        level.destroyBlock(in.getBlockPos(), true);
        check("breaking removes its links", out.links().size() == 1 && farOut.links().isEmpty());
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(in.getBlockPos()).inflate(3));
        check("breaking drops the upgrades", drops.stream().anyMatch(e -> e.getItem().is(ModContent.items().get("range_upgrade"))));
    }

    private static void fluids(ServerLevel level) {
        BlockPos a = new BlockPos(2, 130, 2);
        BlockPos b = a.east(2);
        level.setBlock(a, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3), 3);
        level.setBlock(b, Blocks.CAULDRON.defaultBlockState(), 3);
        PlateBlockEntity in = plate(level, a, "fluid_import_translocator");
        PlateBlockEntity out = plate(level, b, "fluid_export_translocator");
        in.link(out);
        upgrade(in, 1, 1);
        out.setFilter(0, "minecraft:lava");
        in.operate();
        check("fluid whitelist leaves water", level.getBlockState(a).is(Blocks.WATER_CAULDRON));
        out.setFilter(0, "");
        in.operate();
        check("fluid leaves the source", level.getBlockState(a).is(Blocks.CAULDRON));
        check("fluid arrives", level.getBlockState(b).is(Blocks.WATER_CAULDRON));
    }

    private static void power(ServerLevel level) {
        BlockPos a = new BlockPos(2, 140, 2);
        BlockPos b = a.east(2);
        level.setBlock(a, battery().defaultBlockState(), 3);
        level.setBlock(b, battery().defaultBlockState(), 3);
        BarelyCoreBattery source = ((BatteryEntity) level.getBlockEntity(a)).store;
        BarelyCoreBattery sink = ((BatteryEntity) level.getBlockEntity(b)).store;
        source.set(100_000);
        PlateBlockEntity in = plate(level, a, "power_import_translocator");
        PlateBlockEntity out = plate(level, b, "power_export_translocator");
        in.link(out);
        in.operate();
        check("base power is 250 FE a tick", sink.amount() == 250 && source.amount() == 99_750);
        upgrade(in, 0, 4);
        upgrade(in, 1, 1);
        in.operate();
        check("speed 4 capacity 1 is 16k FE a tick", sink.amount() == 16_250);
    }
}
