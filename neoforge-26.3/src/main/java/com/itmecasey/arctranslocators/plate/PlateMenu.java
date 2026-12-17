package com.itmecasey.arctranslocators.plate;

import com.itmecasey.arctranslocators.Kind;
import com.itmecasey.arctranslocators.Menus;
import com.itmecasey.arctranslocators.ModContent;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;

/** A plate's settings. Upgrades are real slots; everything else arrives as a button number. */
public class PlateMenu extends AbstractContainerMenu {
    public static final List<String> UPGRADES = List.of("speed_upgrade", "capacity_upgrade", "range_upgrade");
    public static final int UPGRADE_X = 24;
    public static final int UPGRADE_Y = 18;
    public static final int UPGRADE_STEP = 58;
    public static final int INVENTORY_X = 33;
    public static final int INVENTORY_Y = 150;

    public static final int REDSTONE = 0;
    public static final int ARBITRATION = 1;
    public static final int BLACKLIST = 2;
    public static final int UNLINK = 3;
    public static final int RAISE = 4;
    /** Set filter place n from the carried stack (value 0) or from a registry number plus one. */
    public static final int FILTER = 5;
    private static final int SHIFT = 24;

    private final BlockPos pos;
    private final Player owner;
    private final int upgradeSlots;

    public PlateMenu(int id, Inventory inventory, BlockPos pos) {
        super(Menus.PLATE.type(), id);
        this.pos = pos;
        this.owner = inventory.player;
        PlateBlockEntity plate = plate();
        if (plate == null || plate.isImport()) {
            Container container = plate != null && !owner.level().isClientSide() ? plate.upgrades() : new SimpleContainer(3);
            for (int i = 0; i < 3; i++) {
                String name = UPGRADES.get(i);
                addSlot(new Slot(container, i, UPGRADE_X + i * UPGRADE_STEP, UPGRADE_Y) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return stack.is(ModContent.items().get(name));
                    }
                });
            }
            upgradeSlots = 3;
        } else {
            upgradeSlots = 0;
        }
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
    }

    public PlateBlockEntity plate() {
        return owner.level().getBlockEntity(pos) instanceof PlateBlockEntity plate ? plate : null;
    }

    public static int button(int action, int slot, int value) {
        return action << SHIFT | slot << 20 | value;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        PlateBlockEntity plate = plate();
        if (plate == null || id < 0) {
            return false;
        }
        int slot = id >>> 20 & 15;
        int value = id & 0xFFFFF;
        switch (id >>> SHIFT) {
            case REDSTONE -> plate.cycleRedstone();
            case ARBITRATION -> plate.cycleArbitration();
            case BLACKLIST -> plate.toggleBlacklist();
            case UNLINK -> {
                if (value >= plate.links().size()) {
                    return false;
                }
                plate.unlink(plate.links().get(value));
            }
            case RAISE -> plate.raise(value);
            case FILTER -> plate.setFilter(slot, filterId(plate.kind(), value));
            default -> {
                return false;
            }
        }
        return true;
    }

    private String filterId(Kind kind, int value) {
        if (kind == Kind.FLUID) {
            if (value > 0) {
                return BuiltInRegistries.FLUID.getKey(BuiltInRegistries.FLUID.byId(value - 1)).toString();
            }
            return getCarried().getItem() instanceof BucketItem bucket && bucket.content != Fluids.EMPTY
                    ? BuiltInRegistries.FLUID.getKey(bucket.content).toString() : "";
        }
        if (kind == Kind.ITEM) {
            if (value > 0) {
                return BuiltInRegistries.ITEM.getKey(BuiltInRegistries.ITEM.byId(value - 1)).toString();
            }
            return getCarried().isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(getCarried().getItem()).toString();
        }
        return "";
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < upgradeSlots ? moveItemStackTo(stack, upgradeSlots, slots.size(), true)
                : upgradeSlots > 0 && moveItemStackTo(stack, 0, upgradeSlots, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return plate() != null && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 144;
    }
}
