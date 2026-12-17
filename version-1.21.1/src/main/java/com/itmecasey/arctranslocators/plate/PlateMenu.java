package com.itmecasey.arctranslocators.plate;

import com.itmecasey.arctranslocators.Kind;
import com.itmecasey.arctranslocators.Menus;
import com.itmecasey.arctranslocators.ModContent;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;

/** A plate's settings. Upgrades are real slots; everything else arrives as a button number. */
public class PlateMenu extends AbstractContainerMenu {
    public static final List<String> UPGRADES = List.of("speed_upgrade", "capacity_upgrade", "range_upgrade");
    public static final int UPGRADE_X = 8;
    public static final int UPGRADE_STEP = 56;
    public static final int INVENTORY_X = 8;
    public static final int LINK_ROWS = 3;
    public static final int LINK_ROW = 14;

    public static final int REDSTONE = 0;
    public static final int ARBITRATION = 1;
    public static final int BLACKLIST = 2;
    public static final int UNLINK = 3;
    public static final int RAISE = 4;
    /** Set filter place n from the carried stack (value 0) or from a registry number plus one. */
    public static final int FILTER = 5;
    public static final int SWITCH = 6;
    private static final int SHIFT = 24;

    private final PlateRef ref;
    private final Player owner;
    private final int upgradeSlots;
    /** Where each part of the screen starts. Parts a translocator does not have take no room. */
    public final int filterY;
    public final int upgradeY;
    public final int linksY;
    public final int inventoryY;

    public PlateMenu(int id, Inventory inventory, PlateRef ref) {
        super(Menus.PLATE.type(), id);
        this.ref = ref;
        this.owner = inventory.player;
        Plate plate = plate();
        int y = 40;
        filterY = y;
        if (plate == null || plate.kind() != Kind.POWER) {
            y += 22;
        }
        upgradeY = y;
        boolean hasUpgrades = plate == null || plate.mode() != PlateBlock.Mode.EXPORT;
        if (hasUpgrades) {
            y += 22;
        }
        linksY = y;
        y += 11 + Math.min(LINK_ROWS, plate == null ? 0 : plate.links().size()) * LINK_ROW;
        inventoryY = y + 4;
        if (hasUpgrades) {
            Container container = plate != null && !owner.level().isClientSide() ? plate.upgrades() : new SimpleContainer(3);
            for (int i = 0; i < 3; i++) {
                String name = UPGRADES.get(i);
                addSlot(new Slot(container, i, UPGRADE_X + i * UPGRADE_STEP, upgradeY) {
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
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, INVENTORY_X + column * 18, inventoryY + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, INVENTORY_X + column * 18, inventoryY + 58));
        }
    }

    public Plate plate() {
        return PlateBlockEntity.find(owner.level(), ref);
    }

    public static int button(int action, int slot, int value) {
        return action << SHIFT | slot << 20 | value;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        Plate plate = plate();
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
                // one row less, and maybe upgrade slots again: the screen is laid out anew
                if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                    plate.open(server);
                }
            }
            case RAISE -> plate.raise(value);
            case SWITCH -> plate.toggleOn();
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
            for (var fluid : BuiltInRegistries.FLUID) {
                if (fluid != Fluids.EMPTY && fluid.getBucket() == getCarried().getItem() && fluid.isSource(fluid.defaultFluidState())) {
                    return BuiltInRegistries.FLUID.getKey(fluid).toString();
                }
            }
            return "";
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
        return plate() != null && player.distanceToSqr(ref.pos().getX() + 0.5, ref.pos().getY() + 0.5, ref.pos().getZ() + 0.5) <= 144;
    }
}
