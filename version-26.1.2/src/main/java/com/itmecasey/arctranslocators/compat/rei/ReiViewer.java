package com.itmecasey.arctranslocators.compat.rei;

import me.shedaniel.rei.api.client.view.ViewSearchBuilder;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.world.item.ItemStack;

/** Opens REI's recipe view. Only loaded when REI is installed. */
public final class ReiViewer {
    private ReiViewer() {
    }

    public static void show(ItemStack stack, boolean uses) {
        ViewSearchBuilder search = ViewSearchBuilder.builder();
        (uses ? search.addUsagesFor(EntryStacks.of(stack)) : search.addRecipesFor(EntryStacks.of(stack))).open();
    }
}
