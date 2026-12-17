package com.itmecasey.arctranslocators.script;

import com.itmecasey.arctranslocators.plate.Plate;
import com.itmecasey.arctranslocators.plate.PlateBlockEntity;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** Read-only views of placed translocators for scripts. */
public record WorldReads(MinecraftServer server) implements TranslocatorApi.Reader {
    @Override
    public List<Map<String, Object>> at(String dimension, int x, int y, int z) {
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(dimension)));
        BlockPos pos = new BlockPos(x, y, z);
        if (level == null || !level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof PlateBlockEntity space)) {
            return List.of();
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Plate plate : space.plates()) {
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("side", plate.facing().getName());
            view.put("kind", plate.kind().id);
            view.put("mode", plate.mode().name().toLowerCase(Locale.ROOT));
            view.put("on", plate.on());
            view.put("links", plate.links().stream().map(link -> List.of(link.pos().getX(), link.pos().getY(), link.pos().getZ())).toList());
            view.put("speed", plate.upgrades().getItem(0).getCount());
            view.put("capacity", plate.upgrades().getItem(1).getCount());
            view.put("range", plate.upgrades().getItem(2).getCount());
            out.add(view);
        }
        return out;
    }
}
