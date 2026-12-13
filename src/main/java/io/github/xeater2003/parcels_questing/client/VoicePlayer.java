package io.github.xeater2003.parcels_questing.client;

import io.github.xeater2003.parcels_questing.ClientConfig;
import io.github.xeater2003.parcels_questing.ParcelsQuesting;
import io.github.xeater2003.parcels_questing.data.VoiceInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashSet;
import java.util.Set;

/** Plays one voice line at a time, client side. */
public final class VoicePlayer {
    private static final Set<String> HEARD = new HashSet<>();
    private static SoundInstance sound;
    private static VoiceInfo playing = VoiceInfo.NONE;
    private static int ticks;
    /** True when a screen started it, so leaving what it belongs to stops it. */
    private static boolean fromScreen;

    private VoicePlayer() {
    }

    public static ResourceLocation id(VoiceInfo voice) {
        return ResourceLocation.tryBuild(ParcelsQuesting.MOD_ID, "voices/" + voice.line());
    }

    /** Whether the file is in the voices folder and loaded. */
    public static boolean available(VoiceInfo voice) {
        var id = voice.present() ? id(voice) : null;
        return id != null && Minecraft.getInstance().getSoundManager().getSoundEvent(id) != null;
    }

    public static void play(VoiceInfo voice, boolean screen) {
        stop();
        if (!available(voice)) return;
        float volume = (float) (voice.volume() * ClientConfig.VOLUME.get());
        sound = new SimpleSoundInstance(id(voice), SoundSource.VOICE, volume, voice.pitch(), RandomSource.create(),
                false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        playing = voice;
        fromScreen = screen;
        ticks = 0;
        Minecraft.getInstance().getSoundManager().play(sound);
    }

    public static void stop() {
        if (sound != null) Minecraft.getInstance().getSoundManager().stop(sound);
        sound = null;
        playing = VoiceInfo.NONE;
    }

    /** Called when a screen shows a different line: stops the old one, and may start the new one. */
    static void shown(VoiceInfo voice) {
        if (sound != null && fromScreen && !playing.equals(voice)) stop();
        if (!available(voice) || playing.equals(voice)) return;
        var mode = ClientConfig.AUTO_PLAY.get();
        boolean first = HEARD.add(voice.line());
        if (mode == ClientConfig.AutoPlay.ALWAYS || mode == ClientConfig.AutoPlay.FIRST_OPEN && first) play(voice, true);
    }

    public static boolean isPlaying(VoiceInfo voice) {
        return sound != null && playing.equals(voice);
    }

    /** The subtitle to highlight, or "" when this line isn't playing. */
    static String cue(VoiceInfo voice) {
        return isPlaying(voice) ? voice.cueAt(ticks / 20f) : "";
    }

    /** A small up-and-down movement for the face of whoever is talking. */
    static int bob(VoiceInfo voice) {
        return isPlaying(voice) ? (ticks / 3) % 2 : 0;
    }

    static void tick(ClientTickEvent.Post event) {
        if (sound == null) return;
        ticks++;
        // The sound engine takes a moment to start.
        if (ticks > 10 && !Minecraft.getInstance().getSoundManager().isActive(sound)) stop();
    }
}
