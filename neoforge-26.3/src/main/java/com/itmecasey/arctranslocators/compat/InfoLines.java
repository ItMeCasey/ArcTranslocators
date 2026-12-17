package com.itmecasey.arctranslocators.compat;

import com.itmecasey.arctranslocators.plate.Plate;
import com.itmecasey.arctranslocators.plate.PlateBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.entity.BlockEntity;

/** What SMWTI and Jade show for a translocator: one line for each one in the block space. */
public final class InfoLines {
    private InfoLines() {
    }

    public static List<Component> lines(BlockEntity entity) {
        List<Component> out = new ArrayList<>();
        if (entity instanceof PlateBlockEntity space) {
            for (Plate plate : space.plates()) {
                MutableComponent line = Component.translatable("gui.arctranslocators." + plate.mode().getSerializedName());
                if (!plate.links().isEmpty()) {
                    line.append(", ").append(Component.translatable("gui.arctranslocators.links", plate.links().size()));
                }
                if (!plate.on()) {
                    line.append(", ").append(Component.translatable("info.arctranslocators.switched_off"));
                }
                out.add(line);
            }
        }
        return out;
    }
}
