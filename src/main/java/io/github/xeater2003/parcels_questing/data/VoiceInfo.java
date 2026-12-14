package io.github.xeater2003.parcels_questing.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A recorded line to play. line is a file under config/parcels_questing/voices without ".ogg",
 * e.g. "gug/dirt_snack"; empty means there is no voice.
 */
public record VoiceInfo(String line, List<Cue> cues, float volume, float pitch) {
    public static final VoiceInfo NONE = new VoiceInfo("", List.of(), 1, 1);

    /** A subtitle that starts at this many seconds. */
    public record Cue(float at, String text) {
        static final Codec<Cue> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.fieldOf("at").forGetter(Cue::at),
                Codec.STRING.fieldOf("text").forGetter(Cue::text)).apply(i, Cue::new));
        static final StreamCodec<ByteBuf, Cue> STREAM = StreamCodec.composite(
                ByteBufCodecs.FLOAT, Cue::at, ByteBufCodecs.STRING_UTF8, Cue::text, Cue::new);
    }

    public static final Codec<VoiceInfo> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("line").forGetter(VoiceInfo::line),
            Cue.CODEC.listOf().fieldOf("cues").forGetter(VoiceInfo::cues),
            Codec.FLOAT.fieldOf("volume").forGetter(VoiceInfo::volume),
            Codec.FLOAT.fieldOf("pitch").forGetter(VoiceInfo::pitch)).apply(i, VoiceInfo::new));
    public static final StreamCodec<ByteBuf, VoiceInfo> STREAM = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, VoiceInfo::line, Cue.STREAM.apply(ByteBufCodecs.list()), VoiceInfo::cues,
            ByteBufCodecs.FLOAT, VoiceInfo::volume, ByteBufCodecs.FLOAT, VoiceInfo::pitch, VoiceInfo::new);

    public boolean present() {
        return !line.isEmpty();
    }

    /** The subtitle showing this many seconds into the line, or "". */
    public String cueAt(float seconds) {
        String text = "";
        float latest = -1;
        for (Cue cue : cues) {
            if (cue.at() <= seconds && cue.at() >= latest) {
                latest = cue.at();
                text = cue.text();
            }
        }
        return text;
    }

    /** The contract's own line, or else the trader's greeting. */
    public static VoiceInfo of(Job job) {
        JsonObject own = json(job.voice());
        JsonObject trader = json(job.trader().voice());
        boolean hasOwn = !path(own, "line").isEmpty();
        List<Cue> cues = new ArrayList<>();
        if (hasOwn && own.has("subtitles")) {
            for (JsonElement e : own.getAsJsonArray("subtitles")) {
                JsonObject cue = e.getAsJsonObject();
                cues.add(new Cue(number(cue, "at", 0), cue.get("text").getAsString()));
            }
        }
        return new VoiceInfo(hasOwn ? path(own, "line") : path(trader, "greeting"), cues, volume(own, trader),
                number(trader, "pitch", 1));
    }

    /** Played when the contract is completed, and by its reward letter. */
    public static VoiceInfo completion(Job job) {
        JsonObject own = json(job.voice());
        JsonObject trader = json(job.trader().voice());
        String line = path(own, "completeLine");
        return line.isEmpty() ? NONE : new VoiceInfo(line, List.of(), volume(own, trader), number(trader, "pitch", 1));
    }

    /** The line the trader answers a reply with. */
    public static VoiceInfo reply(Job job, String line) {
        JsonObject trader = json(job.trader().voice());
        return line.isEmpty() ? NONE : new VoiceInfo(line, List.of(), number(trader, "volume", 1), number(trader, "pitch", 1));
    }

    private static float volume(JsonObject own, JsonObject trader) {
        return number(own, "volume", number(trader, "volume", 1));
    }

    private static JsonObject json(Voice voice) {
        return voice == null ? new JsonObject() : voice.json();
    }

    private static float number(JsonObject json, String key, float fallback) {
        return json.has(key) ? json.get(key).getAsFloat() : fallback;
    }

    /** File names are lower case and never include the extension. */
    public static String path(JsonObject json, String key) {
        if (!json.has(key)) return "";
        String text = json.get(key).getAsString().toLowerCase(Locale.ROOT).strip();
        return text.endsWith(".ogg") ? text.substring(0, text.length() - 4) : text;
    }
}
