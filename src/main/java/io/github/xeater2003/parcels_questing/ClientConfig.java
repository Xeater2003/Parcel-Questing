package io.github.xeater2003.parcels_questing;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ClientConfig {
    public enum AutoPlay { OFF, FIRST_OPEN, ALWAYS }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.EnumValue<AutoPlay> AUTO_PLAY = BUILDER
            .comment("Play voice lines by themselves when a contract is opened")
            .defineEnum("voiceAutoPlay", AutoPlay.FIRST_OPEN);
    public static final ModConfigSpec.DoubleValue VOLUME = BUILDER
            .comment("Voice line volume, on top of the game's Voice/Speech slider")
            .defineInRange("voiceVolume", 1.0, 0.0, 2.0);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {
    }
}
