package com.itmecasey.arctranslocators.client;

import com.itmecasey.arctranslocators.Kind;
import com.itmecasey.arctranslocators.plate.Plate;
import com.itmecasey.arctranslocators.plate.PlateRef;
import com.itmecasey.arctranslocators.plate.PlateMenu;
import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.barelycore.api.client.screen.CoreContainerScreen;
import com.itmecasey.barelycore.api.client.widget.GhostFluidSlot;
import com.itmecasey.barelycore.api.client.widget.GhostSlot;
import com.itmecasey.barelycore.api.client.widget.RedstoneButton;
import com.itmecasey.barelycore.api.client.widget.TextButton;
import com.itmecasey.barelycore.api.theme.Theme.Color;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/** A plate's settings: upgrades, redstone, arbitration, filter and its links. */
public class PlateScreen extends CoreContainerScreen<PlateMenu> {
    private static final int WIDTH = 228;
    private static final int HEIGHT = 232;
    private static final int LEFT = 8;
    private static final int CONTROLS_Y = 38;
    private static final int FILTER_Y = 57;
    private static final int LINKS_Y = 89;
    private static final int ROWS = 3;

    private TextButton arbitration;
    private TextButton mode;
    private int page;
    private List<PlateRef> shownLinks = List.of();

    public PlateScreen(PlateMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.arctranslocators." + key, args);
    }

    private void send(int action, int slot, int value) {
        sendButton(PlateMenu.button(action, slot, value));
    }

    @Override
    protected void initWidgets() {
        arbitration = null;
        mode = null;
        Plate plate = menu.plate();
        if (plate == null) {
            return;
        }
        int x = panelLeft();
        int y = panelTop();
        addRenderableWidget(new RedstoneButton(x + LEFT, y + CONTROLS_Y, 14, () -> {
            Plate now = menu.plate();
            return now == null ? 0 : switch (now.redstone()) {
                case 1 -> RedstoneButton.WITH_SIGNAL;
                case 2 -> RedstoneButton.WITHOUT_SIGNAL;
                default -> RedstoneButton.IGNORED;
            };
        }, () -> send(PlateMenu.REDSTONE, 0, 0)));
        arbitration = addRenderableWidget(new TextButton(x + LEFT + 20, y + CONTROLS_Y + 1, 100, Component.empty(),
                () -> send(PlateMenu.ARBITRATION, 0, 0)));
        if (plate.kind() != Kind.POWER) {
            mode = addRenderableWidget(new TextButton(x + LEFT + 126, y + CONTROLS_Y + 1, 86, Component.empty(),
                    () -> send(PlateMenu.BLACKLIST, 0, 0)));
            for (int i = 0; i < Plate.FILTERS; i++) {
                int slot = i;
                int left = x + 33 + i * 18;
                Runnable fromCursor = () -> send(PlateMenu.FILTER, slot, 0);
                if (plate.kind() == Kind.ITEM) {
                    addRenderableWidget(new GhostSlot(left, y + FILTER_Y + 10, () -> item(slot), ItemStack.EMPTY, fromCursor, text("filter"))
                            .onDrop(stack -> send(PlateMenu.FILTER, slot, BuiltInRegistries.ITEM.getId(stack.getItem()) + 1)));
                } else {
                    addRenderableWidget(new GhostFluidSlot(left, y + FILTER_Y + 10, () -> fluid(slot), fromCursor, text("filter"))
                            .onDrop(fluid -> send(PlateMenu.FILTER, slot, BuiltInRegistries.FLUID.getId(fluid) + 1)));
                }
            }
        }
        shownLinks = List.copyOf(plate.links());
        int pages = Math.max(1, (shownLinks.size() + ROWS - 1) / ROWS);
        page = Math.min(page, pages - 1);
        for (int row = 0; row < ROWS; row++) {
            int index = page * ROWS + row;
            if (index >= shownLinks.size()) {
                break;
            }
            int top = y + LINKS_Y + 10 + row * 14;
            if (index > 0) {
                addRenderableWidget(new TextButton(x + WIDTH - 50, top, 20, text("link.up"), () -> send(PlateMenu.RAISE, 0, index)));
            }
            addRenderableWidget(new TextButton(x + WIDTH - 27, top, 19, text("link.remove"), () -> send(PlateMenu.UNLINK, 0, index)));
        }
        if (pages > 1) {
            addRenderableWidget(new TextButton(x + WIDTH - 50, y + LINKS_Y - 3, 20, Component.literal("<"), () -> turn(-1)));
            addRenderableWidget(new TextButton(x + WIDTH - 27, y + LINKS_Y - 3, 19, Component.literal(">"), () -> turn(1)));
        }
        updateLabels(plate);
    }

    private void turn(int by) {
        int pages = Math.max(1, (shownLinks.size() + ROWS - 1) / ROWS);
        page = Math.floorMod(page + by, pages);
        rebuildWidgets();
    }

    private String entry(int slot) {
        Plate plate = menu.plate();
        return plate == null ? "" : plate.filter().get(slot);
    }

    private ItemStack item(int slot) {
        String id = entry(slot);
        return id.isEmpty() ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)));
    }

    private Fluid fluid(int slot) {
        String id = entry(slot);
        return id.isEmpty() ? Fluids.EMPTY : BuiltInRegistries.FLUID.getValue(Identifier.parse(id));
    }

    private void updateLabels(Plate plate) {
        if (arbitration != null) {
            arbitration.setMessage(text("arbitration." + plate.arbitration()));
        }
        if (mode != null) {
            mode.setMessage(text(plate.blacklist() ? "blacklist" : "whitelist"));
        }
    }

    @Override
    protected void updateWidgets() {
        Plate plate = menu.plate();
        if (plate == null) {
            return;
        }
        if (!plate.links().equals(shownLinks)) {
            rebuildWidgets();
            return;
        }
        updateLabels(plate);
    }

    @Override
    protected void drawBackground(Canvas canvas, int mouseX, int mouseY, float partialTick) {
        super.drawBackground(canvas, mouseX, mouseY, partialTick);
        Plate plate = menu.plate();
        if (plate == null) {
            return;
        }
        int x = panelLeft();
        int y = panelTop();
        int color = canvas.color(Color.TEXT);
        if (plate.isImport()) {
            for (int i = 0; i < 3; i++) {
                canvas.text(text("upgrade." + i), x + PlateMenu.UPGRADE_X + i * PlateMenu.UPGRADE_STEP + 20, y + PlateMenu.UPGRADE_Y + 4, color);
            }
        }
        if (plate.kind() != Kind.POWER) {
            canvas.text(text("filter"), x + LEFT, y + FILTER_Y, color);
        }
        canvas.text(text("links", shownLinks.size()), x + LEFT, y + LINKS_Y, color);
        for (int row = 0; row < ROWS; row++) {
            int index = page * ROWS + row;
            if (index >= shownLinks.size()) {
                break;
            }
            PlateRef link = shownLinks.get(index);
            BlockPos other = link.pos();
            Component line = plate.inRange(link)
                    ? text("link", other.getX(), other.getY(), other.getZ())
                    : text("link.out_of_range", other.getX(), other.getY(), other.getZ());
            canvas.text(line, x + LEFT, y + LINKS_Y + 12 + row * 14, color);
        }
    }
}
