package io.github.xeater2003.parcels_questing.progress;

import io.github.xeater2003.parcels_questing.ParcelsQuesting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** All teams' progress, saved with the overworld. Keyed by FTB team ID. */
public class ProgressData extends SavedData {
    private final Map<UUID, TeamProgress> teams = new LinkedHashMap<>();

    /** The last day whose morning hand-in has run. */
    public long lastDay = Long.MIN_VALUE;

    public static ProgressData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new Factory<>(ProgressData::new, ProgressData::load), ParcelsQuesting.MOD_ID);
    }

    public Map<UUID, TeamProgress> teams() {
        return teams;
    }

    private static ProgressData load(CompoundTag tag, HolderLookup.Provider registries) {
        ProgressData data = new ProgressData();
        data.read(tag, registries);
        return data;
    }

    private void read(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.contains("lastDay")) lastDay = tag.getLong("lastDay");
        teams.clear();
        CompoundTag all = tag.getCompound("teams");
        for (String key : all.getAllKeys()) add(UUID.fromString(key), TeamProgress.load(all.getCompound(key), registries));
    }

    public void add(UUID id, TeamProgress progress) {
        progress.onChange(this::setDirty);
        teams.put(id, progress);
    }

    private CompoundTag write(CompoundTag tag, HolderLookup.Provider registries) {
        if (lastDay != Long.MIN_VALUE) tag.putLong("lastDay", lastDay);
        CompoundTag all = new CompoundTag();
        teams.forEach((id, p) -> all.put(id.toString(), p.save(registries)));
        tag.put("teams", all);
        return tag;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        return write(tag, registries);
    }

    private static Path backupFile(MinecraftServer server, String name) {
        if (!name.matches("[A-Za-z0-9_-]+")) throw new IllegalArgumentException("Backup names use letters, digits, _ and -");
        return server.getWorldPath(LevelResource.ROOT).resolve("parcels_questing_backups").resolve(name + ".dat");
    }

    public Path backup(MinecraftServer server, String name) throws IOException {
        Path file = backupFile(server, name);
        if (Files.exists(file)) throw new IOException("Backup '" + name + "' already exists");
        Files.createDirectories(file.getParent());
        NbtIo.writeCompressed(write(new CompoundTag(), server.registryAccess()), file);
        return file;
    }

    public void restore(MinecraftServer server, String name) throws IOException {
        Path file = backupFile(server, name);
        if (!Files.exists(file)) throw new IOException("No backup called '" + name + "'");
        CompoundTag tag = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        if (!tag.contains("teams")) throw new IOException("'" + name + "' is not a progress backup");
        read(tag, server.registryAccess());
        setDirty();
    }
}
