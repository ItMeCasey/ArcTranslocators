package com.itmecasey.arctranslocators.client;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The items shown on a recipe page, as slots, so recipe viewers treat them like any other item. Client only, never synced. */
public class GuideMenu extends AbstractContainerMenu {
    final SimpleContainer shown = new SimpleContainer(10);

    public GuideMenu() {
        super(null, -1);
        for (int n = 0; n < 10; n++) {
            boolean result = n == 9;
            int left = GuideScreen.BODY_X + (GuideScreen.BODY_WIDTH - 120) / 2;
            int x = left + (result ? 100 : n % 3 * 20) + 1;
            int y = GuideScreen.RECIPE_Y + (result ? 20 : n / 3 * 20) + 1;
            addSlot(new Slot(shown, n, x, y, Slot.Section.CONTAINER) {
                @Override
                public boolean isActive() {
                    return hasItem();
                }

                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
