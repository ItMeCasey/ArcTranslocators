package com.itmecasey.arctranslocators.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** The mod's guide. It opens the mod's own book screen. */
public class GuideBookItem extends Item {
    /** Set by the client half. */
    public static Runnable opener = () -> {
    };

    public GuideBookItem(Properties properties) {
        super(properties);
    }

    @Override
    public net.minecraft.world.InteractionResultHolder<net.minecraft.world.item.ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            opener.run();
        }
        return net.minecraft.world.InteractionResultHolder.success(player.getItemInHand(hand));
    }
}
