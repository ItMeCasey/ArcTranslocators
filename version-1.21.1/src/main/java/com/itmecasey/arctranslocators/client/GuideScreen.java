package com.itmecasey.arctranslocators.client;

import com.itmecasey.arctranslocators.ModContent;
import com.itmecasey.arctranslocators.ModInfo;
import com.itmecasey.arctranslocators.compat.jei.TranslocatorsJeiPlugin;
import com.itmecasey.arctranslocators.compat.rei.ReiViewer;
import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.barelycore.api.client.screen.CoreContainerScreen;
import com.itmecasey.barelycore.api.compat.BarelyCoreMods;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import com.itmecasey.barelycore.api.client.widget.GlyphButton;
import com.itmecasey.barelycore.api.client.widget.TextButton;
import com.itmecasey.barelycore.api.gui.Glyph;
import com.itmecasey.barelycore.api.theme.Theme.Color;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** The guide book: chapters down the left, pages with pictures, items and recipes on the right. */
public class GuideScreen extends CoreContainerScreen<GuideMenu> {
    private static final int WIDTH = 336;
    private static final int HEIGHT = 228;
    private static final int SIDE = 98;
    static final int RECIPE_Y = 54;
    static final int BODY_X = SIDE + 10;
    static final int BODY_WIDTH = WIDTH - BODY_X - 10;

    /** A page: its text is {@code book.arctranslocators.<key>}; it shows a picture, a recipe, or neither. */
    record Page(String key, String picture, Recipe recipe) {
    }

    /** A crafting grid as it is shown: three strings of up to three item ids, "" for an empty place. */
    record Recipe(String result, String[] cells) {
    }

    record Chapter(String key, ItemStack icon, List<Page> pages) {
    }

    private List<Chapter> chapters;
    private int chapter;
    private int page;
    private GlyphButton previous;
    private GlyphButton next;

    public GuideScreen() {
        super(new GuideMenu(), Minecraft.getInstance().player.getInventory(), Component.translatable("gui.arctranslocators.guide"), WIDTH, HEIGHT);
    }

    /** Nothing here moves: a click on an item opens its recipes (left) or what it is used in (right), in the installed viewer. */
    @Override
    protected void slotClicked(Slot slot, int slotId, int buttonNum, ClickType input) {
        if (slot == null || !slot.hasItem() || input != ClickType.PICKUP) {
            return;
        }
        ItemStack stack = slot.getItem().copy();
        boolean uses = buttonNum == 1;
        // each viewer's classes are only touched when that viewer is installed
        if (BarelyCoreMods.isLoaded("bei")) {
            try {
                Class.forName("com.itmecasey.bei.client.ViewerFacade").getMethod("showRecipes", ItemStack.class, boolean.class)
                        .invoke(null, stack, uses);
            } catch (ReflectiveOperationException e) {
                System.err.println("Arc Translocators could not open BEI: " + e);
            }
        } else if (BarelyCoreMods.isLoaded("jei")) {
            TranslocatorsJeiPlugin.show(stack, uses);
        } else if (BarelyCoreMods.isLoaded("roughlyenoughitems")) {
            ReiViewer.show(stack, uses);
        } else if (BarelyCoreMods.isLoaded("emi")) {
            com.itmecasey.arctranslocators.compat.emi.EmiViewer.show(stack, uses);
        }
    }

    @Override
    protected void drawLabels(Canvas canvas, int mouseX, int mouseY) {
        canvas.text(title, 8, 6, canvas.color(Color.TEXT));
    }

    private static ItemStack stack(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id.contains(":") ? id : ModInfo.ID + ":" + id)));
    }

    private static Page text(String key) {
        return new Page(key, null, null);
    }

    private static Page picture(String key, String picture) {
        return new Page(key, picture, null);
    }

    private static Page recipe(String result, String... cells) {
        return new Page("recipe", null, new Recipe(result, cells));
    }

    private static List<Chapter> book() {
        String i = "minecraft:iron_ingot", c = "minecraft:copper_ingot", r = "minecraft:redstone", g = "minecraft:gold_ingot";
        String e = "minecraft:ender_pearl", b = "minecraft:bucket", rb = "minecraft:redstone_block", a = "minecraft:amethyst_shard";
        return List.of(
                new Chapter("start", stack("guide_book"), List.of(picture("start.1", "overview"), picture("start.2", "links"))),
                new Chapter("plates", stack("item_translocator"), List.of(picture("plates.items", "item"),
                        picture("plates.fluids", "fluid"), picture("plates.power", "power"))),
                new Chapter("linking", stack("translocator_linker"), List.of(picture("linking.1", "links"), text("linking.2"))),
                new Chapter("sharing", stack("minecraft:comparator"), List.of(text("sharing.1"), text("sharing.2"), text("sharing.3"))),
                new Chapter("upgrades", stack("speed_upgrade"), List.of(text("upgrades.1"), text("upgrades.items"),
                        text("upgrades.fluids"), text("upgrades.power"), text("upgrades.range"))),
                new Chapter("recipes", stack("minecraft:crafting_table"), List.of(
                        recipe("item_translocator", i, r, i, c, e, c, "", "", ""),
                        recipe("fluid_translocator", c, b, c, c, r, c, "", "", ""),
                        recipe("power_translocator", g, rb, g, c, r, c, "", "", ""),
                        recipe("translocator_linker", "", a, "", g, a, g, "", "minecraft:stick", ""),
                        recipe("speed_upgrade", "", r, "", r, "minecraft:clock", r, "", r, ""),
                        recipe("capacity_upgrade", "", i, "", i, "minecraft:chest", i, "", i, ""),
                        recipe("range_upgrade", "", g, "", g, e, g, "", g, ""),
                        recipe("guide_book", "minecraft:book", a, "", "", "", "", "", "", ""))));
    }

    @Override
    protected void initWidgets() {
        if (chapters == null) {
            chapters = book();
        }
        int x = panelLeft();
        int y = panelTop();
        for (int n = 0; n < chapters.size(); n++) {
            int index = n;
            addRenderableWidget(new TextButton(x + 27, y + 30 + n * 22, SIDE - 32,
                    Component.translatable("book.arctranslocators.chapter." + chapters.get(n).key()), () -> open(index)));
        }
        previous = addRenderableWidget(GlyphButton.plain(x + BODY_X, y + HEIGHT - 21, 16, Glyph.CHEVRON_LEFT, () -> false, () -> turn(-1), Component.translatable("gui.arctranslocators.previous")));
        next = addRenderableWidget(GlyphButton.plain(x + WIDTH - 26, y + HEIGHT - 21, 16, Glyph.CHEVRON_RIGHT, () -> false, () -> turn(1), Component.translatable("gui.arctranslocators.next")));
        updateWidgets();
    }

    /** Opens a chapter at its first page. */
    public void open(int index) {
        chapter = Math.floorMod(index, chapters.size());
        page = 0;
    }

    /** Forward or back a page, running on into the neighboring chapter. */
    public void turn(int by) {
        page += by;
        if (page < 0 && chapter > 0) {
            chapter--;
            page = chapters.get(chapter).pages().size() - 1;
        } else if (page >= chapters.get(chapter).pages().size() && chapter < chapters.size() - 1) {
            chapter++;
            page = 0;
        }
        page = Math.max(0, Math.min(page, chapters.get(chapter).pages().size() - 1));
    }

    @Override
    protected void updateWidgets() {
        if (chapters != null) {
            Recipe recipe = chapters.get(chapter).pages().get(page).recipe();
            for (int n = 0; n < 10; n++) {
                String id = recipe == null ? "" : n == 9 ? recipe.result() : recipe.cells()[n];
                menu.shown.setItem(n, id.isEmpty() ? ItemStack.EMPTY : stack(id));
            }
        }
        if (previous != null) {
            previous.active = chapter > 0 || page > 0;
            next.active = chapter < chapters.size() - 1 || page < chapters.get(chapter).pages().size() - 1;
        }
    }

    @Override
    protected void drawBackground(Canvas canvas, int mouseX, int mouseY, float partialTick) {
        super.drawBackground(canvas, mouseX, mouseY, partialTick);
        if (chapters == null) {
            return;
        }
        int x = panelLeft();
        int y = panelTop();
        int color = canvas.color(Color.TEXT);
        canvas.fill(x + SIDE, y + 8, x + SIDE + 1, y + HEIGHT - 8, 0x40808080);
        for (int n = 0; n < chapters.size(); n++) {
            canvas.fakeItem(chapters.get(n).icon(), x + 7, y + 28 + n * 22);
            if (n == chapter) {
                canvas.fill(x + 3, y + 28 + n * 22, x + 5, y + 44 + n * 22, 0xFFB850E4);
            }
        }
        Chapter current = chapters.get(chapter);
        Page shown = current.pages().get(page);
        int bx = x + BODY_X;
        int by = y + 30;
        Component heading = shown.recipe() == null ? Component.translatable("book.arctranslocators." + shown.key() + ".title")
                : stack(shown.recipe().result()).getHoverName();
        canvas.text(heading, bx, y + 14, color);
        canvas.fill(bx, y + 25, x + WIDTH - 10, y + 26, 0xFFB850E4);
        if (shown.picture() != null) {
            int size = 112;
            int px = bx + (BODY_WIDTH - size) / 2;
            canvas.outline(px - 1, by + 1, size + 2, size + 2, 0xFFB850E4);
            canvas.image(ModInfo.ID, "textures/gui/guide/" + shown.picture() + ".png", px, by + 2, size, size, 256, 0xFFFFFFFF);
            by += size + 7;
        }
        if (shown.recipe() != null) {
            recipe(canvas, bx, y + RECIPE_Y);
        } else {
            for (FormattedCharSequence line : canvas.font().split(Component.translatable("book.arctranslocators." + shown.key()), BODY_WIDTH)) {
                canvas.raw().drawString(canvas.font(), line, bx, by, color, false);
                by += 10;
            }
        }
        Component count = Component.literal((page + 1) + " / " + current.pages().size());
        canvas.text(count, bx + (BODY_WIDTH - canvas.textWidth(count)) / 2, y + HEIGHT - 17, color);
    }

    private void recipe(Canvas canvas, int left, int top) {
        int gx = left + (BODY_WIDTH - 120) / 2;
        for (int n = 0; n < 10; n++) {
            boolean result = n == 9;
            int sx = result ? gx + 100 : gx + n % 3 * 20;
            int sy = result ? top + 20 : top + n / 3 * 20;
            canvas.fill(sx, sy, sx + 18, sy + 18, 0x30604080);
            canvas.outline(sx, sy, 18, 18, result ? 0xFFB850E4 : 0x60808080);
        }
        canvas.text(Component.literal("->"), gx + 71, top + 25, canvas.color(Color.TEXT));
    }
}
