package com.itmecasey.arctranslocators.client;

import com.itmecasey.arctranslocators.Kind;
import com.itmecasey.arctranslocators.plate.PlateBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Draws the items riding an Item Import plate's active beams. No entities: models at points along each link. */
public final class PlateRenderer implements BlockEntityRenderer<PlateBlockEntity, PlateRenderer.State> {
    private static final int PER_BEAM = 3;
    private static final float TRIP = 24.0F;

    private record Rider(ItemStackRenderState item, Vec3 offset, float scale, float spin) {
    }

    public static final class State extends BlockEntityRenderState {
        final List<Rider> riders = new ArrayList<>();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PlateBlockEntity plate, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderState.extractBase(plate, state, breakProgress);
        state.riders.clear();
        if (plate.getLevel() == null || plate.plates().stream().noneMatch(p -> p.isImport() && p.kind() == Kind.ITEM)) {
            return;
        }
        BlockPos pos = plate.getBlockPos();
        float time = plate.getLevel().getGameTime() % 24000L + partialTicks;
        for (Beams.Beam beam : Beams.activeFrom(pos)) {
            if (beam.what == null || beam.what.isEmpty() || !beam.items) {
                continue;
            }
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(beam.what)));
            for (int i = 0; i < PER_BEAM; i++) {
                float t = (time / TRIP + (float) i / PER_BEAM) % 1.0F;
                Vec3 point = beam.at(t);
                ItemStackRenderState item = new ItemStackRenderState();
                Minecraft.getInstance().getItemModelResolver().updateForTopItem(item, stack, ItemDisplayContext.GROUND,
                        plate.getLevel(), null, 0);
                // grows out of the source and shrinks into the target
                float scale = 0.4F * Math.min(1.0F, Math.min(t, 1.0F - t) * 6.0F);
                state.riders.add(new Rider(item, point.subtract(pos.getX(), pos.getY(), pos.getZ()), scale, time * 4.0F + i * 120.0F));
            }
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        for (Rider rider : state.riders) {
            poseStack.pushPose();
            poseStack.translate(rider.offset().x, rider.offset().y - 0.12 * rider.scale(), rider.offset().z);
            poseStack.mulPose(Axis.YP.rotationDegrees(rider.spin()));
            poseStack.scale(rider.scale(), rider.scale(), rider.scale());
            rider.item().submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }

    // no @Override: only NeoForge has this on the renderer
    public AABB getRenderBoundingBox(PlateBlockEntity plate) {
        return new AABB(plate.getBlockPos()).inflate(9.0);
    }
}
