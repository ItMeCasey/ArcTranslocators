package com.itmecasey.arctranslocators.client;

import com.itmecasey.arctranslocators.Kind;
import com.itmecasey.arctranslocators.plate.Plate;
import com.itmecasey.arctranslocators.plate.PlateBlock;
import com.itmecasey.arctranslocators.plate.PlateMenu;
import com.itmecasey.arctranslocators.plate.PlateRef;
import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.barelycore.api.client.screen.CoreContainerScreen;
import com.itmecasey.barelycore.api.client.widget.GhostFluidSlot;
import com.itmecasey.barelycore.api.client.widget.GhostSlot;
import com.itmecasey.barelycore.api.client.widget.GlyphButton;
import com.itmecasey.barelycore.api.client.widget.RedstoneButton;
import com.itmecasey.barelycore.api.client.widget.SlideSwitch;
import com.itmecasey.barelycore.api.gui.Glyph;
import com.itmecasey.barelycore.api.theme.Theme.Color;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/** A translocator's settings: a row of glyph buttons, the filter, the upgrades under it, then its links. */
public class PlateScreen extends CoreContainerScreen<PlateMenu> {
    private static final int WIDTH = 176;
    private static final int LEFT = 8;
    private static final int BUTTON = 16;
    private static final int CONTROLS_Y = 20;
    private static final int ROWS = PlateMenu.LINK_ROWS;
    private static final int ROW = PlateMenu.LINK_ROW;
    private static final Glyph[] SHARING = {Glyph.DIST_ROUND_ROBIN, Glyph.DIST_FIRST_TO_LAST, Glyph.PLAY};

    private int page;
    private List<PlateRef> shownLinks = List.of();
    private String shownState = "";

    public PlateScreen(PlateMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, menu.inventoryY + 82);
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.arctranslocators." + key, args);
    }

    private void send(int action, int slot, int value) {
        sendButton(PlateMenu.button(action, slot, value));
    }

    private void glyph(int x, int y, int size, Glyph glyph, Component name, Runnable press) {
        addRenderableWidget(GlyphButton.plain(panelLeft() + x, panelTop() + y, size, glyph, () -> false, press, name));
    }

    private static String state(Plate plate) {
        return plate.mode() + "/" + plate.arbitration() + "/" + plate.blacklist() + "/" + plate.links();
    }

    @Override
    protected void initWidgets() {
        Plate plate = menu.plate();
        if (plate == null) {
            return;
        }
        shownState = state(plate);
        int x = panelLeft();
        int y = panelTop();
        addRenderableWidget(new RedstoneButton(x + LEFT, y + CONTROLS_Y, BUTTON, () -> {
            Plate now = menu.plate();
            return now == null ? 0 : switch (now.redstone()) {
                case 1 -> RedstoneButton.WITH_SIGNAL;
                case 2 -> RedstoneButton.WITHOUT_SIGNAL;
                default -> RedstoneButton.IGNORED;
            };
        }, () -> send(PlateMenu.REDSTONE, 0, 0)));
        glyph(LEFT + 20, CONTROLS_Y, BUTTON, SHARING[Math.floorMod(plate.arbitration(), 3)], text("arbitration." + plate.arbitration()),
                () -> send(PlateMenu.ARBITRATION, 0, 0));
        if (plate.kind() != Kind.POWER) {
            boolean black = plate.blacklist();
            glyph(LEFT + 40, CONTROLS_Y, BUTTON, black ? Glyph.FILTER_BLACKLIST : Glyph.FILTER_WHITELIST,
                    text(black ? "blacklist" : "whitelist"), () -> send(PlateMenu.BLACKLIST, 0, 0));
            for (int i = 0; i < Plate.FILTERS; i++) {
                int slot = i;
                int left = x + 7 + i * 18;
                Runnable fromCursor = () -> send(PlateMenu.FILTER, slot, 0);
                if (plate.kind() == Kind.ITEM) {
                    addRenderableWidget(new GhostSlot(left, y + menu.filterY, () -> item(slot), ItemStack.EMPTY, fromCursor, text("filter"))
                            .onDrop(stack -> send(PlateMenu.FILTER, slot, BuiltInRegistries.ITEM.getId(stack.getItem()) + 1)));
                } else {
                    addRenderableWidget(new GhostFluidSlot(left, y + menu.filterY, () -> fluid(slot), fromCursor, text("filter"))
                            .onDrop(fluid -> send(PlateMenu.FILTER, slot, BuiltInRegistries.FLUID.getId(fluid) + 1)));
                }
            }
        }
        addRenderableWidget(new SlideSwitch(x + LEFT + (plate.kind() == Kind.POWER ? 42 : 62), y + CONTROLS_Y + 2, () -> {
            Plate now = menu.plate();
            return now != null && now.on();
        }, () -> send(PlateMenu.SWITCH, 0, 0), Component.empty()));
        shownLinks = List.copyOf(plate.links());
        int pages = pages();
        page = Math.min(page, pages - 1);
        for (int row = 0; row < ROWS; row++) {
            int index = page * ROWS + row;
            if (index >= shownLinks.size()) {
                break;
            }
            int top = menu.linksY + 11 + row * ROW;
            if (index > 0) {
                glyph(WIDTH - 36, top, 12, Glyph.PRIORITY_UP, text("link.up"), () -> send(PlateMenu.RAISE, 0, index));
            }
            glyph(WIDTH - 20, top, 12, Glyph.TRASH, text("link.remove"), () -> send(PlateMenu.UNLINK, 0, index));
        }
        if (pages > 1) {
            glyph(WIDTH - 36, menu.linksY - 2, 12, Glyph.CHEVRON_LEFT, text("previous"), () -> turn(-1));
            glyph(WIDTH - 20, menu.linksY - 2, 12, Glyph.CHEVRON_RIGHT, text("next"), () -> turn(1));
        }
    }

    private int pages() {
        return Math.max(1, (shownLinks.size() + ROWS - 1) / ROWS);
    }

    private void turn(int by) {
        page = Math.floorMod(page + by, pages());
        rebuildWidgets();
    }

    private String entry(int slot) {
        Plate plate = menu.plate();
        return plate == null ? "" : plate.filter().get(slot);
    }

    private ItemStack item(int slot) {
        String id = entry(slot);
        return id.isEmpty() ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    private Fluid fluid(int slot) {
        String id = entry(slot);
        return id.isEmpty() ? Fluids.EMPTY : BuiltInRegistries.FLUID.get(ResourceLocation.parse(id));
    }

    @Override
    protected void updateWidgets() {
        Plate plate = menu.plate();
        if (plate != null && !state(plate).equals(shownState)) {
            rebuildWidgets();
        }
    }

    @Override
    protected void drawLabels(Canvas canvas, int mouseX, int mouseY) {
        canvas.text(title, LEFT, 6, canvas.color(Color.TEXT));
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
        PlateBlock.Mode mode = plate.mode();
        Component label = text(mode.getSerializedName());
        int labelX = x + WIDTH - LEFT - canvas.textWidth(label);
        canvas.text(label, labelX, y + CONTROLS_Y + 4, color);
        canvas.glyphIn(mode == PlateBlock.Mode.IMPORT ? Glyph.MODE_IMPORT : mode == PlateBlock.Mode.EXPORT ? Glyph.MODE_EXPORT : Glyph.MODE_OFF,
                labelX - 15, y + CONTROLS_Y + 2, 12, 12, color);
        if (mode != PlateBlock.Mode.EXPORT) {
            for (int i = 0; i < 3; i++) {
                canvas.text(text("upgrade." + i), x + PlateMenu.UPGRADE_X + i * PlateMenu.UPGRADE_STEP + 20, y + menu.upgradeY + 4, color);
            }
        }
        canvas.text(text("links", shownLinks.size()), x + LEFT, y + menu.linksY, color);
        for (int row = 0; row < ROWS; row++) {
            int index = page * ROWS + row;
            if (index >= shownLinks.size()) {
                break;
            }
            PlateRef link = shownLinks.get(index);
            BlockPos other = link.pos();
            int top = y + menu.linksY + 11 + row * ROW;
            canvas.fill(x + 7, top - 1, x + WIDTH - 7, top + 13, 0x18808080);
            Component line = text(plate.inRange(link) ? "link" : "link.out_of_range", other.getX(), other.getY(), other.getZ());
            canvas.text(line, x + LEFT + 2, top + 2, plate.inRange(link) ? color : 0xFFD05050);
        }
    }
}
