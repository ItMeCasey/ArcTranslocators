package com.itmecasey.arctranslocators.item;

import com.itmecasey.arctranslocators.Kind;
import com.itmecasey.arctranslocators.plate.PlateBlock;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A plate in the hand. It can go into a block space that already holds one plate, on another side of it. */
public class PlateItem extends BlockItem {
    public PlateItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        BlockPos space;
        Direction face;
        BlockState there = level.getBlockState(clicked);
        if (there.getBlock() instanceof PlateBlock && context.getClickedFace() == there.getValue(PlateBlock.FACING).getOpposite()) {
            // on the front of a plate: the new one goes on the opposite side of the same space
            space = clicked;
            face = context.getClickedFace();
        } else {
            space = clicked.relative(context.getClickedFace());
            face = context.getClickedFace().getOpposite();
            there = level.getBlockState(space);
        }
        if (!(there.getBlock() instanceof PlateBlock) || there.getValue(PlateBlock.SECOND) != PlateBlock.Second.NONE
                || there.getValue(PlateBlock.FACING) == face || !PlateBlock.hasHost(level, space, face)) {
            return super.useOn(context);
        }
        if (context.getPlayer() != null && !context.getPlayer().mayUseItemAt(space, face.getOpposite(), context.getItemInHand())) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            String name = BuiltInRegistries.ITEM.getKey(this).getPath();
            Kind kind = Kind.valueOf(name.split("_")[0].toUpperCase(Locale.ROOT));
            level.setBlock(space, there.setValue(PlateBlock.SECOND, PlateBlock.Second.of(kind, PlateBlock.Mode.OFF)).setValue(PlateBlock.SECOND_FACING, face), 3);
            level.playSound(null, space, net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("block.copper.place")), SoundSource.BLOCKS, 1.0F, 1.0F);
            if (context.getPlayer() == null || !context.getPlayer().hasInfiniteMaterials()) {
                context.getItemInHand().shrink(1);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
