package com.itmecasey.arctranslocators.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;

/** The color a fluid's beam is drawn in. */
final class FluidColors {
    private FluidColors() {
    }

    static int of(Fluid fluid) {
        if (fluid == Fluids.WATER || fluid == Fluids.FLOWING_WATER || fluid == Fluids.EMPTY) {
            return 0x3F76E4;
        }
        if (fluid == Fluids.LAVA || fluid == Fluids.FLOWING_LAVA) {
            return 0xFF6A10;
        }
        var level = Minecraft.getInstance().level;
        BlockState block = fluid.defaultFluidState().createLegacyBlock();
        if (level != null && !block.isAir()) {
            MapColor color = block.getMapColor(level, Minecraft.getInstance().player.blockPosition());
            if (color.col != 0) {
                return color.col;
            }
        }
        return 0x3F76E4;
    }
}
