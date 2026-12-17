package com.itmecasey.arctranslocators.compat.emi;

import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.world.item.ItemStack;

/** Opens EMI's recipe view. Only loaded when EMI is installed. */
public final class EmiViewer {
    private EmiViewer() {
    }

    public static void show(ItemStack stack, boolean uses) {
        if (uses) {
            EmiApi.displayUses(EmiStack.of(stack));
        } else {
            EmiApi.displayRecipes(EmiStack.of(stack));
        }
    }
}
