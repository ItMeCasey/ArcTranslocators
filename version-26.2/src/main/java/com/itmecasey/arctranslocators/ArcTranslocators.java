package com.itmecasey.arctranslocators;

import com.itmecasey.arctranslocators.plate.PlateMenu;
import com.itmecasey.arctranslocators.plate.PulsePayload;
import com.itmecasey.arctranslocators.script.KubeJsBridge;
import com.itmecasey.arctranslocators.script.ModJsBridge;
import com.itmecasey.arctranslocators.script.TranslocatorApi;
import com.itmecasey.arctranslocators.script.WorldReads;
import com.itmecasey.barelycore.api.compat.BarelyCoreMods;
import com.itmecasey.barelycore.api.event.BarelyCoreEvents;
import com.itmecasey.barelycore.api.menu.BarelyCoreMenu;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;
import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations;
import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations.Entry;
import com.itmecasey.barelycore.api.registration.BarelyCoreTabs;
import java.util.ArrayList;
import java.util.List;
import com.itmecasey.arctranslocators.plate.PlateRef;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Everything the mod registers and wires up, through Barely Core. */
public final class ArcTranslocators {
    private static final String BOOK_GIVEN = "arctranslocators_guide_book";

    private ArcTranslocators() {
    }

    public static void init(java.nio.file.Path gameDir) {
        List<Entry<Block>> blocks = new ArrayList<>();
        for (String name : Names.PLATES) {
            blocks.add(new Entry<>(ModInfo.ID, name, id -> ModContent.blocks().get(name)));
        }
        BarelyCoreRegistrations.registerAll(Registries.BLOCK, blocks);

        List<Entry<Item>> items = new ArrayList<>();
        for (String name : Names.ITEMS) {
            items.add(new Entry<>(ModInfo.ID, name, id -> ModContent.items().get(name)));
        }
        BarelyCoreRegistrations.registerAll(Registries.ITEM, items);

        List<Entry<BlockEntityType<?>>> types = new ArrayList<>();
        types.add(new Entry<>(ModInfo.ID, "plate", id -> ModContent.plateType()));
        BarelyCoreRegistrations.registerAll(Registries.BLOCK_ENTITY_TYPE, types);

        List<Entry<DataComponentType<?>>> components = new ArrayList<>();
        components.add(new Entry<>(ModInfo.ID, "from", id -> ModContent.FROM));
        components.add(new Entry<>(ModInfo.ID, "from_face", id -> ModContent.FROM_FACE));
        BarelyCoreRegistrations.registerAll(Registries.DATA_COMPONENT_TYPE, components);

        Menus.PLATE = BarelyCoreMenu.register(ModInfo.ID, "plate", PlateRef.STREAM_CODEC, PlateMenu::new);

        BarelyCorePayloads.playToClient(PulsePayload.TYPE, PulsePayload.CODEC, (payload, player) -> PulsePayload.handler.accept(payload));

        BarelyCoreTabs.register(ModInfo.ID, "main", Component.translatable("itemGroup.arctranslocators"),
                () -> ModContent.items().get("translocator_linker"), output -> ModContent.items().values().forEach(output::accept));

        BarelyCoreEvents.playerJoin(ArcTranslocators::giveBook);

        BarelyCoreEvents.serverStarted(server -> TranslocatorApi.read(new WorldReads(server)));
        BarelyCoreEvents.serverStopping(server -> TranslocatorApi.read(null));
        if (BarelyCoreMods.isLoaded("modjs")) {
            ModJsBridge.install();
        }
        if (BarelyCoreMods.isLoaded("kubejs")) {
            KubeJsBridge.install(gameDir);
        }
    }

    public static void giveBook(Player player) {
        if (player.entityTags().contains(BOOK_GIVEN)) {
            return;
        }
        player.addTag(BOOK_GIVEN);
        ItemStack book = new ItemStack(ModContent.items().get("guide_book"));
        if (!player.getInventory().add(book)) {
            net.minecraft.world.level.block.Block.popResource(player.level(), player.blockPosition(), book);
        }
    }
}
