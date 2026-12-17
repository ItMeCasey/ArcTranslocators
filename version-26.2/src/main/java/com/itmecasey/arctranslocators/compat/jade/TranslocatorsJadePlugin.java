package com.itmecasey.arctranslocators.compat.jade;

import com.itmecasey.arctranslocators.ModContent;
import com.itmecasey.arctranslocators.compat.InfoLines;
import com.itmecasey.arctranslocators.plate.PlateBlock;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/** Jade finds this by its annotation; the server sends the lines and the client prints them. */
@WailaPlugin
public class TranslocatorsJadePlugin implements IWailaPlugin {
    private static final String TAG = "arctranslocators_lines";

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(ServerData.INSTANCE, PlateBlock.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Lines.INSTANCE, PlateBlock.class);
    }

    private enum ServerData implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            BlockEntity entity = accessor.getBlockEntity();
            if (entity != null) {
                data.store(TAG, ComponentSerialization.CODEC.listOf(), InfoLines.lines(entity));
            }
        }

        @Override
        public Identifier getUid() {
            return Identifier.fromNamespaceAndPath(ModContent.MODID, "translocator_data");
        }
    }

    private enum Lines implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            List<Component> lines = accessor.getServerData().read(TAG, ComponentSerialization.CODEC.listOf()).orElse(List.of());
            lines.forEach(tooltip::add);
        }

        @Override
        public Identifier getUid() {
            return Identifier.fromNamespaceAndPath(ModContent.MODID, "translocator");
        }
    }
}
