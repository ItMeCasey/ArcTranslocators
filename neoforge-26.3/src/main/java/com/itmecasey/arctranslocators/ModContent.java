package com.itmecasey.arctranslocators;

import com.itmecasey.arctranslocators.item.GuideBookItem;
import com.itmecasey.arctranslocators.item.LinkerItem;
import com.itmecasey.arctranslocators.item.PlateItem;
import com.itmecasey.arctranslocators.plate.PlateBlock;
import com.itmecasey.arctranslocators.plate.PlateBlockEntity;
import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

/** Every block and item. Only touch once the game has opened its registries. */
public final class ModContent {
    public static final String MODID = ModInfo.ID;

    public static final DataComponentType<GlobalPos> FROM = DataComponentType.<GlobalPos>builder()
            .persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC).build();

    public static final DataComponentType<Direction> FROM_FACE = DataComponentType.<Direction>builder()
            .persistent(Direction.CODEC).networkSynchronized(Direction.STREAM_CODEC).build();

    private static final Map<String, Block> BLOCKS = new LinkedHashMap<>();
    private static final Map<String, Item> ITEMS = new LinkedHashMap<>();
    private static BlockEntityType<PlateBlockEntity> plateType;

    static {
        for (String name : Names.PLATES) {
            Kind kind = name.startsWith("item") ? Kind.ITEM : name.startsWith("fluid") ? Kind.FLUID : Kind.POWER;
            PlateBlock block = new PlateBlock(kind, name.contains("import"), BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id(name)))
                    .strength(1.5F).sound(SoundType.COPPER).noOcclusion().pushReaction(PushReaction.POPPED));
            BLOCKS.put(name, block);
            ITEMS.put(name, new PlateItem(block, props(name).useBlockDescriptionPrefix()));
        }
        ITEMS.put("translocator_linker", new LinkerItem(props("translocator_linker").stacksTo(1)));
        ITEMS.put("speed_upgrade", new Item(props("speed_upgrade").stacksTo(Rates.MAX_SPEED)));
        ITEMS.put("capacity_upgrade", new Item(props("capacity_upgrade").stacksTo(Rates.MAX_CAPACITY)));
        ITEMS.put("range_upgrade", new Item(props("range_upgrade").stacksTo(Rates.MAX_RANGE)));
        ITEMS.put("guide_book", new GuideBookItem(props("guide_book").stacksTo(1)));
    }

    private ModContent() {
    }

    private static Item.Properties props(String name) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id(name)));
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    public static Map<String, Block> blocks() {
        return BLOCKS;
    }

    public static Map<String, Item> items() {
        return ITEMS;
    }

    public static synchronized BlockEntityType<PlateBlockEntity> plateType() {
        if (plateType == null) {
            plateType = BarelyCoreRegistrations.blockEntityType(PlateBlockEntity::new, BLOCKS.values().toArray(Block[]::new));
        }
        return plateType;
    }
}
