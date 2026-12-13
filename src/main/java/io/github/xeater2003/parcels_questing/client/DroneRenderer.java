package io.github.xeater2003.parcels_questing.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.xeater2003.parcels_questing.logistics.Drone;
import io.github.xeater2003.parcels_questing.logistics.Logistics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** The drone is drawn as its item model, with the cargo hanging underneath. */
class DroneRenderer extends EntityRenderer<Drone> {
    DroneRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    private static void item(ItemStack stack, Drone drone, PoseStack pose, MultiBufferSource buffers, int light) {
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.NONE, light,
                OverlayTexture.NO_OVERLAY, pose, buffers, drone.level(), drone.getId());
    }

    @Override
    public void render(Drone drone, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, 0.3, 0);
        if (!drone.landed()) pose.mulPose(Axis.ZP.rotationDegrees((float) Math.sin((drone.tickCount + partial) * 0.3) * 3));
        item(Logistics.DRONE_MODEL.get().getDefaultInstance(), drone, pose, buffers, light);
        if (!drone.cargo().isEmpty()) {
            pose.translate(0, -0.3, 0);
            pose.scale(0.4f, 0.4f, 0.4f);
            item(drone.cargo(), drone, pose, buffers, light);
        }
        pose.popPose();
        super.render(drone, yaw, partial, pose, buffers, light);
    }

    @SuppressWarnings("deprecation")
    @Override
    public ResourceLocation getTextureLocation(Drone drone) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
