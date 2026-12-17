package com.itmecasey.arctranslocators.client;

import com.itmecasey.arctranslocators.Kind;
import com.itmecasey.arctranslocators.plate.PlateBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Draws the items riding an Item Import plate's active beams. No entities: models at points along each link. */
public final class PlateRenderer implements BlockEntityRenderer<PlateBlockEntity> {
    private static final int PER_BEAM = 3;
    private static final float TRIP = 24.0F;

    @Override
    public void render(PlateBlockEntity plate, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (plate.getLevel() == null || plate.plates().stream().noneMatch(p -> p.isImport() && p.kind() == Kind.ITEM)) {
            return;
        }
        BlockPos pos = plate.getBlockPos();
        float time = plate.getLevel().getGameTime() % 24000L + partialTicks;
        for (Beams.Beam beam : Beams.activeFrom(pos)) {
            if (beam.what == null || beam.what.isEmpty() || !beam.items) {
                continue;
            }
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(beam.what)));
            for (int i = 0; i < PER_BEAM; i++) {
                float t = (time / TRIP + (float) i / PER_BEAM) % 1.0F;
                Vec3 offset = beam.at(t).subtract(pos.getX(), pos.getY(), pos.getZ());
                // grows out of the source and shrinks into the target
                float scale = 0.4F * Math.min(1.0F, Math.min(t, 1.0F - t) * 6.0F);
                poseStack.pushPose();
                poseStack.translate(offset.x, offset.y - 0.12 * scale, offset.z);
                poseStack.mulPose(Axis.YP.rotationDegrees(time * 4.0F + i * 120.0F));
                poseStack.scale(scale, scale, scale);
                int lit = LevelRenderer.getLightColor(plate.getLevel(), BlockPos.containing(beam.at(t)));
                Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.GROUND, lit, OverlayTexture.NO_OVERLAY,
                        poseStack, buffers, plate.getLevel(), 0);
                poseStack.popPose();
            }
        }
    }

    // no @Override: only NeoForge has this on the renderer
    public AABB getRenderBoundingBox(PlateBlockEntity plate) {
        return new AABB(plate.getBlockPos()).inflate(9.0);
    }
}
