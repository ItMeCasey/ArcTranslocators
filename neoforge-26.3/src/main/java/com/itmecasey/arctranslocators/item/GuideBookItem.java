package com.itmecasey.arctranslocators.item;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;

/** The mod's guide: a written book with its own cover. */
public class GuideBookItem extends Item {
    public static final int PAGES = 8;

    public GuideBookItem(Properties properties) {
        super(properties.component(DataComponents.WRITTEN_BOOK_CONTENT, content()));
    }

    private static WrittenBookContent content() {
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int i = 1; i <= PAGES; i++) {
            pages.add(Filterable.passThrough(Component.translatable("book.arctranslocators.page" + i)));
        }
        return new WrittenBookContent(Filterable.passThrough("Arc Translocators"), "ItMeCasey", 0, pages, true);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        player.openItemGui(player.getItemInHand(hand), hand);
        return InteractionResult.SUCCESS;
    }
}
