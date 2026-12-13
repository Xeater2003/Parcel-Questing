package io.github.xeater2003.parcels_questing.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import java.util.List;
import io.github.xeater2003.parcels_questing.ParcelsQuesting;
import io.github.xeater2003.parcels_questing.data.DataLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Trader skins from config/parcels_questing/skins: flat faces, and the 3D figure on contracts (slim model). */
final class Skins {
    private static final ResourceLocation FALLBACK =
            ResourceLocation.withDefaultNamespace("textures/entity/player/slim/steve.png");
    private static final Map<String, ResourceLocation> CACHE = new HashMap<>();

    private Skins() {
    }

    private static ResourceLocation texture(String skin) {
        return CACHE.computeIfAbsent(skin, name -> {
            Path root = DataLoader.folder().resolve("skins").normalize();
            Path file = root.resolve(name + ".png").normalize();
            if (name.isBlank() || !file.startsWith(root) || !Files.exists(file)) return FALLBACK;
            try (InputStream in = Files.newInputStream(file)) {
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ParcelsQuesting.MOD_ID,
                        "skins/" + Integer.toHexString(name.hashCode()));
                Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(NativeImage.read(in)));
                return id;
            } catch (IOException e) {
                ParcelsQuesting.LOGGER.warn("Could not read skin {}: {}", file, e.getMessage());
                return FALLBACK;
            }
        });
    }

    /** One skin region and its overlay layer, scaled. */
    private static void part(GuiGraphics g, ResourceLocation skin, int x, int y, int w, int h, int scale,
                             int u, int v, int overlayU, int overlayV) {
        g.blit(skin, x, y, w * scale, h * scale, u, v, w, h, 64, 64);
        g.blit(skin, x, y, w * scale, h * scale, overlayU, overlayV, w, h, 64, 64);
    }

    static void face(GuiGraphics g, String name, int x, int y, int scale) {
        part(g, texture(name), x, y, 8, 8, scale, 8, 8, 40, 8);
    }

    /** How far the body is turned away from facing the player, towards the contract text. */
    private static final float BODY_TURN = -15;
    private static PlayerModel<LivingEntity> model;

    /**
     * The trader as a 3D figure whose head follows the mouse. x is the middle of the figure and y the top of
     * the head; scale is screen pixels per skin pixel (32 skin pixels tall). A hidden body is a black
     * silhouette with the face showing.
     */
    static void body(GuiGraphics g, String name, boolean hideBody, int x, int y, int scale, int mouseX, int mouseY) {
        if (model == null) {
            model = new PlayerModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), true);
            model.young = false;
        }
        // Where the head should look: at the mouse, as if it were a little way in front of the screen.
        float dx = mouseX - x;
        float dy = mouseY - (y + 4 * scale);
        float depth = 40 * scale;
        float yaw = Math.clamp((float) Math.atan2(-dx, depth), -0.7f, 0.7f);
        float pitch = Math.clamp((float) Math.atan2(dy, Math.hypot(dx, depth)), -0.4f, 0.4f);
        model.head.yRot = yaw - (float) Math.toRadians(BODY_TURN);
        model.head.xRot = pitch;
        model.hat.copyFrom(model.head);

        PoseStack pose = g.pose();
        pose.pushPose();
        // The model's origin is the neck; its units are sixteenths.
        pose.translate(x, y + 8 * scale, 100);
        pose.scale(16 * scale, 16 * scale, -16 * scale);
        pose.mulPose(Axis.YP.rotationDegrees(BODY_TURN));
        Lighting.setupForEntityInInventory();
        VertexConsumer buffer = g.bufferSource().getBuffer(RenderType.entityTranslucent(texture(name)));
        int color = hideBody ? 0xFF000000 : 0xFFFFFFFF;
        for (ModelPart part : List.of(model.head, model.hat)) {
            part.render(pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }
        for (ModelPart part : List.of(model.body, model.jacket, model.rightArm, model.rightSleeve, model.leftArm,
                model.leftSleeve, model.rightLeg, model.rightPants, model.leftLeg, model.leftPants)) {
            part.render(pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
        }
        g.flush();
        Lighting.setupFor3DItems();
        pose.popPose();
    }
}
