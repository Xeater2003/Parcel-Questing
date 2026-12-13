package io.github.xeater2003.parcels_questing.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.xeater2003.parcels_questing.ParcelsQuesting;
import io.github.xeater2003.parcels_questing.data.DataLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.neoforged.neoforge.event.AddPackFindersEvent;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * A built-in resource pack made on the fly from config/parcels_questing/voices, so pack makers only add
 * .ogg files. New files are picked up when resources reload (F3+T).
 */
public class VoicePack extends AbstractPackResources {
    private VoicePack(PackLocationInfo info) {
        super(info);
    }

    static void add(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
        var info = new PackLocationInfo("parcels_questing_voices", Component.literal("Parcels Questing voices"),
                PackSource.BUILT_IN, Optional.empty());
        var supplier = new Pack.ResourcesSupplier() {
            @Override
            public PackResources openPrimary(PackLocationInfo location) {
                return new VoicePack(location);
            }

            @Override
            public PackResources openFull(PackLocationInfo location, Pack.Metadata metadata) {
                return new VoicePack(location);
            }
        };
        event.addRepositorySource(packs -> packs.accept(Pack.readMetaAndCreate(info, supplier, PackType.CLIENT_RESOURCES,
                new PackSelectionConfig(true, Pack.Position.TOP, false))));
    }

    private static Path folder() {
        return DataLoader.folder().resolve("voices");
    }

    /** Line name to file. Names Minecraft can't use (capitals, spaces) are reported and skipped. */
    private static Map<String, Path> files() {
        Map<String, Path> files = new LinkedHashMap<>();
        Path root = folder();
        if (!Files.isDirectory(root)) return files;
        try (Stream<Path> found = Files.walk(root)) {
            found.filter(p -> p.toString().endsWith(".ogg")).sorted().forEach(p -> {
                String name = root.relativize(p).toString().replace('\\', '/');
                name = name.substring(0, name.length() - 4);
                if (ResourceLocation.isValidPath(name)) files.put(name, p);
                else ParcelsQuesting.LOGGER.warn("Voice file {} skipped: use lower case letters, digits, _ and -", p);
            });
        } catch (IOException e) {
            ParcelsQuesting.LOGGER.warn("Could not list voice files: {}", e.getMessage());
        }
        return files;
    }

    private static IoSupplier<InputStream> text(String content) {
        return () -> new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
    }

    private static IoSupplier<InputStream> soundsJson() {
        JsonObject all = new JsonObject();
        for (String name : files().keySet()) {
            JsonObject sound = new JsonObject();
            sound.addProperty("name", ParcelsQuesting.MOD_ID + ":voices/" + name);
            sound.addProperty("stream", true);
            JsonArray sounds = new JsonArray();
            sounds.add(sound);
            JsonObject event = new JsonObject();
            // Shown by Minecraft's subtitles setting.
            event.addProperty("subtitle", "Voice: " + name.split("/")[0].replace('_', ' '));
            event.add("sounds", sounds);
            all.add("voices/" + name, event);
        }
        return text(all.toString());
    }

    @Override
    public IoSupplier<InputStream> getRootResource(String... path) {
        return path.length == 1 && path[0].equals("pack.mcmeta")
                ? text("{\"pack\":{\"pack_format\":34,\"description\":\"Trader voice lines\"}}") : null;
    }

    @Override
    public IoSupplier<InputStream> getResource(PackType type, ResourceLocation location) {
        if (type != PackType.CLIENT_RESOURCES || !location.getNamespace().equals(ParcelsQuesting.MOD_ID)) return null;
        String path = location.getPath();
        if (path.equals("sounds.json")) return soundsJson();
        if (!path.startsWith("sounds/voices/") || !path.endsWith(".ogg")) return null;
        Path file = files().get(path.substring("sounds/voices/".length(), path.length() - 4));
        return file == null ? null : IoSupplier.create(file);
    }

    @Override
    public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
        if (type != PackType.CLIENT_RESOURCES || !namespace.equals(ParcelsQuesting.MOD_ID) || !path.startsWith("sounds")) return;
        files().forEach((name, file) -> output.accept(
                ResourceLocation.fromNamespaceAndPath(namespace, "sounds/voices/" + name + ".ogg"), IoSupplier.create(file)));
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return type == PackType.CLIENT_RESOURCES ? Set.of(ParcelsQuesting.MOD_ID) : Set.of();
    }

    @Override
    public void close() {
    }
}
