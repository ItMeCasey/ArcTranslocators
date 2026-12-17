package com.itmecasey.arctranslocators.neoforge.dev;

import com.itmecasey.arctranslocators.ModContent;
import com.itmecasey.arctranslocators.Names;
import com.itmecasey.arctranslocators.plate.PlateBlockEntity;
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
                    pulse(level, 4, "minecraft:water");
                    pulse(level, 8, "");
                }
            });
        }
    }

    private static void pulse(ServerLevel level, int z, String what) {
        BlockPos from = new BlockPos(0, g + 1, z);
        BarelyCorePayloads.sendToTracking(level, from, new PulsePayload(from, new BlockPos(5, g + 1, z), what, 80));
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
            if (minecraft.level != null && minecraft.player != null && minecraft.gui.screen() == null && ++idle > 60) {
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
        if (minecraft.gui.overlay() != null || minecraft.level != null || minecraft.gui.screen() == null || ++idle < 20) {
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
            Screenshot.grab(minecraft.gameDirectory, "translocators_" + name + ".png", minecraft.gameRenderer.mainRenderTarget(), 1, message -> {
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

    private static PlateBlockEntity plate(ServerLevel level, int x, int z) {
        return (PlateBlockEntity) level.getBlockEntity(new BlockPos(x, g + 1, z));
    }

    private static void scene() {
        String[] kinds = {"item", "fluid", "power"};
        String[] hosts = {"minecraft:barrel", "minecraft:glass", "minecraft:blast_furnace"};
        for (int i = 0; i < 3; i++) {
            int z = i * 4;
            for (int x : new int[] {0, 5}) {
                command("setblock " + x + " " + g + " " + z + " " + hosts[i]);
                command("setblock " + x + " " + (g + 1) + " " + z + " arctranslocators:" + kinds[i]
                        + (x == 0 ? "_import" : "_export") + "_translocator[facing=down]");
            }
        }
        onServer(player -> {
            ServerLevel level = player.level();
            for (int i = 0; i < 3; i++) {
                PlateBlockEntity in = plate(level, 0, i * 4);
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
            if (!Minecraft.getInstance().gui.hud.isHidden()) { Minecraft.getInstance().gui.hud.toggle(); }
            command("tp @s 2.5 " + (g + 2.2) + " -4.6 0 22");
            onServer(player -> {
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
        });
        shot(120, "01_beams");
        then(5, () -> command("tp @s 7.4 " + (g + 3) + " -3.2 42 34"));
        shot(60, "02_beams_side");
        then(5, () -> command("tp @s 0.5 " + (g + 1.3) + " -1.3 0 52"));
        shot(50, "03_item_import_close");
        then(5, () -> command("tp @s 5.5 " + (g + 1.3) + " 2.7 0 52"));
        shot(50, "04_fluid_export_close");
        then(5, () -> command("tp @s 0.5 " + (g + 1.3) + " 6.7 0 52"));
        shot(50, "05_power_import_close");
        then(5, () -> {
            if (Minecraft.getInstance().gui.hud.isHidden()) { Minecraft.getInstance().gui.hud.toggle(); }
            command("tp @s 2.5 " + (g + 2.2) + " -4.6 0 22");
            onServer(player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModContent.items().get("translocator_linker"))));
        });
        shot(70, "06_linker_held");
        then(5, () -> onServer(player -> plate(player.level(), 0, 0).open(player)));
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
        then(30, () -> Minecraft.getInstance().gui.setScreen(new InventoryScreen(Minecraft.getInstance().player)));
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
        then(40, () -> {
            System.out.println("TRANSLOCATORS-TOUR done");
            Minecraft.getInstance().stop();
        });
    }

    private static void guide(int chapter, int pages) {
        if (Minecraft.getInstance().gui.screen() instanceof com.itmecasey.arctranslocators.client.GuideScreen book) {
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
