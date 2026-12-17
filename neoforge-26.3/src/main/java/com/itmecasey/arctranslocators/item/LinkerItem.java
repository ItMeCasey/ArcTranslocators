package com.itmecasey.arctranslocators.item;

import com.itmecasey.arctranslocators.ModContent;
import com.itmecasey.arctranslocators.plate.PlateBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Sneak-use a plate to pick it, use a second plate to link them, use a plate with nothing picked for its settings. */
public class LinkerItem extends Item {
    public LinkerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof PlateBlockEntity plate)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server) {
            use(server, context.getItemInHand(), plate);
        }
        return InteractionResult.SUCCESS;
    }

    /** What the linker does to a plate, on the server. */
    public static void use(ServerPlayer player, ItemStack linker, PlateBlockEntity plate) {
        Level level = plate.getLevel();
        BlockPos pos = plate.getBlockPos();
        if (player.isSecondaryUseActive()) {
            linker.set(ModContent.FROM, GlobalPos.of(level.dimension(), pos));
            say(player, "from", pos.getX(), pos.getY(), pos.getZ());
            return;
        }
        GlobalPos from = linker.get(ModContent.FROM);
        if (from == null) {
            plate.open(player);
            return;
        }
        if (!from.dimension().equals(level.dimension())) {
            say(player, "other_dimension");
            return;
        }
        if (from.pos().equals(pos)) {
            plate.open(player);
            return;
        }
        if (!level.isLoaded(from.pos()) || !(level.getBlockEntity(from.pos()) instanceof PlateBlockEntity source)) {
            linker.remove(ModContent.FROM);
            say(player, "from_missing");
            return;
        }
        if (source.kind() != plate.kind()) {
            say(player, "wrong_type");
            return;
        }
        if (source.isImport() == plate.isImport()) {
            say(player, plate.isImport() ? "both_import" : "both_export");
            return;
        }
        PlateBlockEntity in = source.isImport() ? source : plate;
        PlateBlockEntity out = source.isImport() ? plate : source;
        switch (in.link(out)) {
            case LINKED -> say(player, in.inRange(out.getBlockPos()) ? "linked" : "linked_out_of_range");
            case EXISTS -> say(player, "already_linked");
            case FULL -> say(player, "links_full");
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSecondaryUseActive() && stack.has(ModContent.FROM)) {
            if (player instanceof ServerPlayer server) {
                stack.remove(ModContent.FROM);
                say(server, "cleared");
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    private static void say(ServerPlayer player, String key, Object... args) {
        player.sendOverlayMessage(Component.translatable("message.arctranslocators." + key, args));
    }
}
