package com.itmecasey.arctranslocators.neoforge.dev;

import com.itmecasey.arctranslocators.ModContent;
import com.itmecasey.arctranslocators.Names;
import com.itmecasey.arctranslocators.plate.Plate;
import com.itmecasey.arctranslocators.plate.PlateBlockEntity;
import com.itmecasey.arctranslocators.plate.PlateRef;
import net.minecraft.core.Direction;
import com.itmecasey.arctranslocators.plate.PlateMenu;
import com.itmecasey.arctranslocators.plate.PulsePayload;
import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import com.itmecasey.barelycore.api.event.BarelyCoreEvents;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;

/**
 * Development-only. {@code ARCTRANSLOCATORS_TOUR=shots} builds a scene, saves frames to {@code run/screenshots} and quits;
 * {@code play} builds the same scene with a stocked inventory and leaves the game to the player. Driven from inside the game.
 */
public final class Tour {
    private static final boolean PLAY = "play".equals(System.getenv("ARCTRANSLOCATORS_TOUR"));
    private static final String WORLD = PLAY ? "arctranslocators_play" : "arctranslocators_shots";

    private record Step(int delay, Runnable action) {
    }

    private static final Deque<Step> STEPS = new ArrayDeque<>();
    private static volatile String fluidShown = "minecraft:water";
    private static boolean loading;
    private static boolean planned;
    private static int idle;
    private static int wait;
    private static int g;

    private Tour() {
    }

    public static void install() {
        BarelyCoreClient.tick(minecraft -> tick());
        // the fluid and power rows have no lasting source in vanilla, so their beams are kept lit for the pictures
        if (!PLAY) {
            BarelyCoreEvents.serverTick(server -> {
                ServerLevel level = server.overworld();
                if (g != 0 && level.getGameTime() % 8 == 0) {
                    pulse(level, 4, fluidShown);
                    pulse(level, 8, "");
                }
            });
        }
    }

    private static void pulse(ServerLevel level, int z, String what) {
        BlockPos from = new BlockPos(0, g + 1, z);
        BarelyCorePayloads.sendToTracking(level, from, new PulsePayload(new PlateRef(from, Direction.DOWN), new PlateRef(new BlockPos(5, g + 1, z), Direction.DOWN), what, 80));
    }

    private static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (PLAY && planned && STEPS.isEmpty()) {
            return;
        }
        if (!PLAY && minecraft.mouseHandler.isMouseGrabbed()) {
            minecraft.mouseHandler.releaseMouse();
        }
        if (!loading) {
            createWorld(minecraft);
        } else if (!planned) {
            if (minecraft.level != null && minecraft.player != null && minecraft.screen == null && ++idle > 60) {
                planned = true;
                g = minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0);
                plan();
                wait = 5;
            }
        } else {
            if (wait > 0) {
                wait--;
                return;
            }
            Step step = STEPS.poll();
            if (step != null) {
                step.action().run();
                wait = STEPS.isEmpty() ? 0 : STEPS.peek().delay();
            }
        }
    }

    private static void createWorld(Minecraft minecraft) {
        if (minecraft.getOverlay() != null || minecraft.level != null || minecraft.screen == null || ++idle < 20) {
            return;
        }
        if (!PLAY) {
            minecraft.options.pauseOnLostFocus = false;
            minecraft.options.chatVisibility().set(ChatVisiblity.HIDDEN);
        }
        LevelStorageSource source = minecraft.getLevelSource();
        if (source.levelExists(WORLD)) {
            try (LevelStorageSource.LevelStorageAccess access = source.createAccess(WORLD)) {
                access.deleteLevel();
            } catch (IOException e) {
                System.out.println("TRANSLOCATORS-TOUR could not delete the old world: " + e);
            }
        }
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE,
                new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
        loading = true;
        idle = 0;
        minecraft.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(0L, false, false),
                registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                new TitleScreen());
    }

    private static void then(int delay, Runnable action) {
        STEPS.add(new Step(delay, action));
    }

    private static void shot(int delay, String name) {
        then(delay, () -> {
            Minecraft minecraft = Minecraft.getInstance();
            Screenshot.grab(minecraft.gameDirectory, "translocators_" + name + ".png", minecraft.getMainRenderTarget(), 1, message -> {
            });
        });
    }

    private static void onServer(Consumer<ServerPlayer> action) {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().get(0)));
    }

    private static void command(String text) {
        onServer(player -> {
            MinecraftServer server = player.level().getServer();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput().withEntity(player), text);
        });
    }

    private static Plate plate(ServerLevel level, int x, int z) {
        return ((PlateBlockEntity) level.getBlockEntity(new BlockPos(x, g + 1, z))).plate(Direction.DOWN);
    }

    private static void scene() {
        command("setblock 2 " + g + " -1 minecraft:barrel");
        command("setblock 2 " + (g + 1) + " -1 arctranslocators:item_translocator[facing=down]");
        String[] kinds = {"item", "fluid", "power"};
        String[] hosts = {"minecraft:barrel", "minecraft:glass", "minecraft:blast_furnace"};
        for (int i = 0; i < 3; i++) {
            int z = i * 4;
            for (int x : new int[] {0, 5}) {
                command("setblock " + x + " " + g + " " + z + " " + hosts[i]);
                command("setblock " + x + " " + (g + 1) + " " + z + " arctranslocators:" + kinds[i]
                        + "_translocator[facing=down]");
            }
        }
        onServer(player -> {
            ServerLevel level = player.level();
            for (int i = 0; i < 3; i++) {
                Plate in = plate(level, 0, i * 4);
                in.upgrades().setItem(2, new ItemStack(ModContent.items().get("range_upgrade"), 1));
                in.link(plate(level, 5, i * 4));
            }
            plate(level, 0, 0).upgrades().setItem(0, new ItemStack(ModContent.items().get("speed_upgrade"), 2));
            Container source = (Container) level.getBlockEntity(new BlockPos(0, g, 0));
            for (int slot = 0; slot < source.getContainerSize(); slot++) {
                source.setItem(slot, new ItemStack(slot % 2 == 0 ? Items.DIAMOND : Items.GOLD_INGOT, 64));
            }
        });
    }

    private static void plan() {
        then(1, () -> {
            command("time set noon");
            command("weather clear");
            command("tp @s 2.5 " + g + " -5 0 10");
        });
        then(30, Tour::scene);
        if (PLAY) {
            then(20, () -> onServer(player -> {
                var inventory = player.getInventory();
                inventory.clearContent();
                int slot = 0;
                for (String name : Names.ITEMS) {
                    Item item = new Item(name);
                    inventory.setItem(slot++, item.stack());
                }
            }));
            return;
        }
        then(10, () -> {
            if (!Minecraft.getInstance().options.hideGui) { Minecraft.getInstance().options.hideGui = !Minecraft.getInstance().options.hideGui; }
            command("tp @s 2.5 " + (g + 2.2) + " -4.6 0 22");
            onServer(player -> {
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
        });
        shot(120, "01_beams");
        // a close look with the HUD on, for SMWTI or Jade when one of them is installed
        then(5, () -> {
            if (Minecraft.getInstance().options.hideGui) {
                Minecraft.getInstance().options.hideGui = !Minecraft.getInstance().options.hideGui;
            }
            command("tp @s 0.5 " + (g + 1.2) + " -1.5 0 39");
        });
        shot(80, "00_info");
        then(5, () -> {
            Minecraft.getInstance().options.hideGui = !Minecraft.getInstance().options.hideGui;
            command("tp @s 2.5 " + (g + 2.2) + " -4.6 0 22");
        });
        then(2, () -> fluidShown = "minecraft:lava");
        shot(70, "21_lava");
        then(2, () -> fluidShown = "minecraft:water");
        then(5, () -> command("tp @s 7.4 " + (g + 3) + " -3.2 42 34"));
        shot(60, "02_beams_side");
        then(5, () -> command("tp @s 0.5 " + (g + 1.3) + " -1.3 0 52"));
        shot(50, "03_item_import_close");
        then(5, () -> command("tp @s 5.5 " + (g + 1.3) + " 2.7 0 52"));
        shot(50, "04_fluid_export_close");
        then(5, () -> command("tp @s 0.5 " + (g + 1.3) + " 6.7 0 52"));
        shot(50, "05_power_import_close");
        then(5, () -> {
            if (Minecraft.getInstance().options.hideGui) { Minecraft.getInstance().options.hideGui = !Minecraft.getInstance().options.hideGui; }
            command("tp @s 2.5 " + (g + 2.2) + " -4.6 0 22");
            onServer(player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModContent.items().get("translocator_linker"))));
        });
        shot(70, "06_linker_held");
        then(5, () -> onServer(player -> {
            // settings open on a plain right click, here with a stick in hand
            BlockPos pos = new BlockPos(0, g + 1, 0);
            ItemStack linker = player.getMainHandItem().copy();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            var state = player.level().getBlockState(pos);
            state.useItemOn(player.getMainHandItem(), player.level(), player, InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos).add(0, 0.15, 0), Direction.UP, pos, false));
            System.out.println("TRANSLOCATORS-TOUR right click with a stick opened settings: " + (player.containerMenu instanceof PlateMenu));
            player.setItemInHand(InteractionHand.MAIN_HAND, linker);
        }));
        shot(40, "07_gui_import");
        then(5, () -> Minecraft.getInstance().player.closeContainer());
        then(10, () -> onServer(player -> plate(player.level(), 5, 4).open(player)));
        shot(40, "08_gui_export");
        then(5, () -> Minecraft.getInstance().player.closeContainer());
        then(10, () -> onServer(player -> {
            var inventory = player.getInventory();
            inventory.clearContent();
            for (int i = 0; i < Names.ITEMS.size(); i++) {
                inventory.setItem(9 + i, new ItemStack(ModContent.items().get(Names.ITEMS.get(i))));
            }
            player.setGameMode(GameType.SURVIVAL);
        }));
        then(30, () -> Minecraft.getInstance().setScreen(new InventoryScreen(Minecraft.getInstance().player)));
        shot(40, "09_icons");
        then(5, () -> {
            Minecraft.getInstance().player.closeContainer();
            onServer(player -> {
                player.getInventory().clearContent();
                player.getInventory().setSelectedSlot(0);
                player.getInventory().setItem(0, new ItemStack(ModContent.items().get("guide_book")));
            });
        });
        then(30, () -> {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND);
        });
        shot(50, "10_book");
        then(5, () -> guide(1, 0));
        shot(30, "11_book_plates");
        then(5, () -> guide(4, 0));
        shot(30, "12_book_upgrades");
        then(5, () -> guide(5, 6));
        shot(30, "13_book_recipe");
        // click the recipe's result: with BEI installed its recipe window opens
        then(5, () -> {
            var screen = Minecraft.getInstance().screen;
            int x = (screen.width - 336) / 2 + 108 + (218 - 120) / 2 + 109;
            int y = (screen.height - 228) / 2 + 54 + 29;
            var event = new net.minecraft.client.input.MouseButtonEvent(x, y,
                    new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
            screen.mouseClicked(event, false);
            screen.mouseReleased(event);
        });
        shot(50, "14_book_click");
        then(5, () -> {
            if (com.itmecasey.barelycore.api.compat.BarelyCoreMods.isLoaded("bei")) {
                try {
                    Class<?> facade = Class.forName("com.itmecasey.bei.client.ViewerFacade");
                    ItemStack linker = new ItemStack(ModContent.items().get("translocator_linker"));
                    Object set = facade.getMethod("setBookmarked", ItemStack.class, boolean.class).invoke(null, linker, true);
                    Object has = facade.getMethod("bookmarked", ItemStack.class).invoke(null, linker);
                    System.out.println("TRANSLOCATORS-TOUR bei bookmark set=" + set + " bookmarked=" + has);
                    facade.getMethod("setBookmarked", ItemStack.class, boolean.class).invoke(null, linker, false);
                } catch (ReflectiveOperationException e) {
                    System.out.println("TRANSLOCATORS-TOUR bei failed " + e);
                }
            }
            Minecraft.getInstance().setScreen(null);
        });
        then(10, () -> {
            if (!Minecraft.getInstance().options.hideGui) {
                Minecraft.getInstance().options.hideGui = !Minecraft.getInstance().options.hideGui;
            }
            onServer(player -> {
                player.getInventory().clearContent();
                player.setGameMode(GameType.CREATIVE);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
            layouts();
        });
        then(10, () -> command("tp @s 2.5 " + (g + 1.6) + " 25.2 0 12"));
        shot(140, "15_side_to_side");
        then(5, () -> command("tp @s 2 " + (g + 2.4) + " 45.2 0 20"));
        shot(140, "16_side_to_top");
        then(5, () -> {
            command("setblock 0 " + (g + 3) + " 63 minecraft:barrier");
            command("tp @s 0.5 " + (g + 4) + " 63.5 0 32");
        });
        shot(160, "17_one_to_many");
        then(5, () -> {
            command("setblock 0 " + (g + 3) + " 87 minecraft:barrier");
            command("tp @s 0.5 " + (g + 4) + " 87.5 0 32");
        });
        shot(160, "18_many_to_one");
        then(5, () -> {
            barrel(0, 115);
            barrel(2, 115);
            onServer(player -> {
                ServerLevel level = player.level();
                // both plates go in the way a player places them: the item, used on each barrel's face
                place(player, "item_translocator", new BlockPos(0, g, 115), Direction.EAST);
                place(player, "item_translocator", new BlockPos(2, g, 115), Direction.WEST);
                System.out.println("TRANSLOCATORS-TOUR gap block: " + level.getBlockState(new BlockPos(1, g, 115)));
                PlateBlockEntity space = (PlateBlockEntity) level.getBlockEntity(new BlockPos(1, g, 115));
                Plate in = space.plate(Direction.WEST);
                in.upgrades().setItem(0, new ItemStack(ModContent.items().get("speed_upgrade"), 2));
                in.link(space.plate(Direction.EAST));
                Container box = (Container) level.getBlockEntity(new BlockPos(0, g, 115));
                for (int slot = 0; slot < box.getContainerSize(); slot++) {
                    box.setItem(slot, new ItemStack(Items.DIAMOND, 64));
                }
            });
            command("tp @s 1.5 " + (g + 0.2) + " 112.6 0 24");
        });
        shot(140, "20_one_block_gap");
        fpsCheck();
        then(40, () -> {
            System.out.println("TRANSLOCATORS-TOUR done");
            Minecraft.getInstance().stop();
        });
    }

    private static void place(ServerPlayer player, String name, BlockPos host, Direction face) {
        ItemStack stack = new ItemStack(ModContent.items().get(name));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(host).add(face.getUnitVec3().scale(0.5)),
                        face, host, false)));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    private static int fpsSum;
    private static int fpsLow;
    private static int fpsBaseline;

    /** Frame rate from one camera position, first over empty grass and then with 24 busy links in view. */
    private static void fpsCheck() {
        then(5, () -> {
            var options = Minecraft.getInstance().options;
            options.enableVsync().set(false);
            options.framerateLimit().set(260);
            options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
            command("setblock 0 " + (g + 5) + " 130 minecraft:barrier");
            command("tp @s 0.5 " + (g + 6) + " 130.5 0 32");
        });
        sample(160, "no links");
        then(5, () -> {
            for (int row = 0; row < 8; row++) {
                int z = 135 + row * 2;
                for (int pair = 0; pair < 3; pair++) {
                    int x = -8 + pair * 6;
                    barrel(x, z);
                    put(x, 1, z, true, "down");
                    barrel(x + 4, z);
                    put(x + 4, 1, z, false, "down");
                }
            }
            onServer(player -> {
                for (int row = 0; row < 8; row++) {
                    int z = 135 + row * 2;
                    for (int pair = 0; pair < 3; pair++) {
                        int x = -8 + pair * 6;
                        link(player.level(), new BlockPos(x, g + 1, z), new BlockPos(x + 4, g + 1, z), new BlockPos(x, g, z));
                    }
                }
            });
        });
        shot(150, "19_fps_24_links");
        sample(20, "24 busy links");
    }

    /** Lets the scene settle, then reads the game's frame counter once a second for ten seconds. */
    private static void sample(int settle, String name) {
        then(settle, () -> {
            fpsSum = 0;
            fpsLow = Integer.MAX_VALUE;
        });
        for (int i = 0; i < 10; i++) {
            then(20, () -> {
                int fps = Minecraft.getInstance().getFps();
                fpsSum += fps;
                fpsLow = Math.min(fpsLow, fps);
            });
        }
        then(1, () -> {
            int average = fpsSum / 10;
            String against = fpsBaseline == 0 ? "" : " (" + (average * 100 / Math.max(1, fpsBaseline)) + "% of no links)";
            if (fpsBaseline == 0) {
                fpsBaseline = average;
            }
            System.out.println("TRANSLOCATORS-TOUR fps " + name + ": average " + average + ", lowest " + fpsLow + against);
        });
    }

    private static void barrel(int x, int z) {
        command("setblock " + x + " " + g + " " + z + " minecraft:barrel");
    }

    private static void put(int x, int y, int z, boolean in, String facing) {
        command("setblock " + x + " " + (g + y) + " " + z + " arctranslocators:item_translocator[facing=" + facing + "]");
    }

    /** Four item layouts, spaced out along z. */
    private static void layouts() {
        // side to side: plates on the facing sides of two barrels
        barrel(0, 30);
        barrel(5, 30);
        put(1, 0, 30, true, "west");
        put(4, 0, 30, false, "east");
        // side to top
        barrel(0, 50);
        barrel(4, 50);
        put(1, 0, 50, true, "west");
        put(4, 1, 50, false, "down");
        // one to many
        barrel(0, 68);
        put(0, 1, 68, true, "down");
        for (int x : new int[] {-3, 0, 3}) {
            barrel(x, 71);
            put(x, 1, 71, false, "down");
        }
        // many to one
        barrel(0, 95);
        put(0, 1, 95, false, "down");
        for (int x : new int[] {-3, 0, 3}) {
            barrel(x, 92);
            put(x, 1, 92, true, "down");
        }
        onServer(player -> {
            ServerLevel level = player.level();
            link(level, new BlockPos(1, g, 30), new BlockPos(4, g, 30), new BlockPos(0, g, 30));
            link(level, new BlockPos(1, g, 50), new BlockPos(4, g + 1, 50), new BlockPos(0, g, 50));
            for (int x : new int[] {-3, 0, 3}) {
                link(level, new BlockPos(0, g + 1, 68), new BlockPos(x, g + 1, 71), new BlockPos(0, g, 68));
                link(level, new BlockPos(x, g + 1, 92), new BlockPos(0, g + 1, 95), new BlockPos(x, g, 92));
            }
        });
    }

    private static void link(ServerLevel level, BlockPos from, BlockPos to, BlockPos source) {
        Plate in = ((PlateBlockEntity) level.getBlockEntity(from)).plates().iterator().next();
        in.upgrades().setItem(0, new ItemStack(ModContent.items().get("speed_upgrade"), 2));
        in.upgrades().setItem(2, new ItemStack(ModContent.items().get("range_upgrade"), 2));
        in.link(((PlateBlockEntity) level.getBlockEntity(to)).plates().iterator().next());
        Container box = (Container) level.getBlockEntity(source);
        for (int slot = 0; slot < box.getContainerSize(); slot++) {
            box.setItem(slot, new ItemStack(slot % 2 == 0 ? Items.DIAMOND : Items.GOLD_INGOT, 64));
        }
    }

    private static void guide(int chapter, int pages) {
        if (Minecraft.getInstance().screen instanceof com.itmecasey.arctranslocators.client.GuideScreen book) {
            book.open(chapter);
            for (int i = 0; i < pages; i++) {
                book.turn(1);
            }
        }
    }

    private record Item(String name) {
        ItemStack stack() {
            net.minecraft.world.item.Item item = ModContent.items().get(name);
            int count = name.endsWith("_translocator") ? 16 : name.startsWith("range") ? 2 : name.endsWith("_upgrade") ? 4 : 1;
            return new ItemStack(item, count);
        }
    }
}
