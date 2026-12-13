package io.github.xeater2003.parcels_questing.client;

import com.mojang.blaze3d.platform.NativeImage;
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

/** Trader skins from config/parcels_questing/skins, drawn flat from the front (slim model). */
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

    /** 14 x 32 pixels times scale. A hidden body is a black silhouette with the face showing. */
    static void body(GuiGraphics g, String name, boolean hideBody, int x, int y, int scale) {
        ResourceLocation skin = texture(name);
        if (hideBody) g.setColor(0, 0, 0, 1);
        part(g, skin, x + 3 * scale, y + 8 * scale, 8, 12, scale, 20, 20, 20, 36);
        part(g, skin, x, y + 8 * scale, 3, 12, scale, 44, 20, 44, 36);
        part(g, skin, x + 11 * scale, y + 8 * scale, 3, 12, scale, 36, 52, 52, 52);
        part(g, skin, x + 3 * scale, y + 20 * scale, 4, 12, scale, 4, 20, 4, 36);
        part(g, skin, x + 7 * scale, y + 20 * scale, 4, 12, scale, 20, 52, 4, 52);
        g.setColor(1, 1, 1, 1);
        face(g, name, x + 3 * scale, y, scale);
    }
}
