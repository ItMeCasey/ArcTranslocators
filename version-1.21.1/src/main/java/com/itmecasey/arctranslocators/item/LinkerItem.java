package com.itmecasey.arctranslocators.item;

import com.itmecasey.arctranslocators.ModContent;
import com.itmecasey.arctranslocators.plate.Plate;
import com.itmecasey.arctranslocators.plate.PlateBlock;
import com.itmecasey.arctranslocators.plate.PlateBlockEntity;
import com.itmecasey.arctranslocators.plate.PlateRef;
import net.minecraft.core.Direction;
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
            use(server, context.getItemInHand(),
                    plate.plate(PlateBlock.clicked(plate.getBlockState(), plate.getBlockPos(), context.getClickLocation())));
        }
        return InteractionResult.SUCCESS;
    }

    /** What the linker does to a plate, on the server. */
    public static void use(ServerPlayer player, ItemStack linker, Plate plate) {
        Level level = player.level();
        PlateRef ref = plate.ref();
        BlockPos pos = ref.pos();
        if (player.isSecondaryUseActive()) {
            linker.set(ModContent.FROM, GlobalPos.of(level.dimension(), pos));
            linker.set(ModContent.FROM_FACE, ref.face());
            say(player, "from", pos.getX(), pos.getY(), pos.getZ());
            return;
        }
        GlobalPos from = linker.get(ModContent.FROM);
        Direction fromFace = linker.getOrDefault(ModContent.FROM_FACE, Direction.DOWN);
        if (from == null) {
            plate.open(player);
            return;
        }
        if (!from.dimension().equals(level.dimension())) {
            say(player, "other_dimension");
            return;
        }
        if (from.pos().equals(pos) && fromFace == ref.face()) {
            plate.open(player);
            return;
        }
        Plate source = PlateBlockEntity.find(level, new PlateRef(from.pos(), fromFace));
        if (source == null) {
            linker.remove(ModContent.FROM);
            say(player, "from_missing");
            return;
        }
        if (source.kind() != plate.kind()) {
            say(player, "wrong_type");
            return;
        }
        // From becomes the Import, unless one end already has a direction
        boolean reversed = source.mode() == PlateBlock.Mode.EXPORT || plate.mode() == PlateBlock.Mode.IMPORT;
        Plate in = reversed ? plate : source;
        Plate out = reversed ? source : plate;
        if (in.mode() == PlateBlock.Mode.EXPORT) {
            say(player, "both_export");
            return;
        }
        if (out.mode() == PlateBlock.Mode.IMPORT) {
            say(player, "both_import");
            return;
        }
        switch (in.link(out)) {
            case LINKED -> say(player, in.inRange(out.ref()) ? "linked" : "linked_out_of_range");
            case EXISTS -> say(player, "already_linked");
            case FULL -> say(player, "links_full");
        }
    }

    @Override
    public net.minecraft.world.InteractionResultHolder<net.minecraft.world.item.ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSecondaryUseActive() && stack.has(ModContent.FROM)) {
            if (player instanceof ServerPlayer server) {
                stack.remove(ModContent.FROM);
                say(server, "cleared");
            }
            return net.minecraft.world.InteractionResultHolder.success(player.getItemInHand(hand));
        }
        return net.minecraft.world.InteractionResultHolder.pass(player.getItemInHand(hand));
    }

    private static void say(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("message.arctranslocators." + key, args), true);
    }
}
