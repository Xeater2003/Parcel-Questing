package io.github.xeater2003.parcels_questing;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ServerConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue CONTRACT_SECONDS = BUILDER
            .comment("Seconds between contract envelopes arriving in the mailbox")
            .defineInRange("mailContractSeconds", 60, 1, 86400);
    public static final ModConfigSpec.IntValue MAX_ACTIVE = BUILDER
            .comment("No new envelope arrives while the team has this many active contracts")
            .defineInRange("mailMaxActive", 3, 1, 1000);
    public static final ModConfigSpec.IntValue HAND_IN_TIME = BUILDER
            .comment("Time of day (ticks) when the mailbox outbox is emptied")
            .defineInRange("handInTime", 20, 0, 23999);

    private static ModConfigSpec.IntValue value(String name, int fallback, String comment) {
        return BUILDER.comment(comment).defineInRange(name, fallback, 0, 1_000_000);
    }

    public static final ModConfigSpec.IntValue COMPUTER_LEVEL =
            value("computerLevel", 10, "Team level for the computer, and from which contracts arrive by e-mail");
    public static final ModConfigSpec.IntValue COMPUTER_ENERGY =
            value("computerEnergyPerSecond", 10, "FE the computer uses each second");
    public static final ModConfigSpec.IntValue EMAIL_SECONDS =
            BUILDER.comment("Seconds between contract e-mails").defineInRange("emailContractSeconds", 180, 1, 86400);
    public static final ModConfigSpec.IntValue EMAIL_MAX_UNACCEPTED = value("emailMaxUnaccepted", 3, "Unaccepted contract e-mails");
    public static final ModConfigSpec.IntValue EMAIL_MAX_ACTIVE = value("emailMaxActive", 5, "Active contracts");
    public static final ModConfigSpec.IntValue ENDGAME_MAX_UNACCEPTED = value("endgameMaxUnaccepted", 1, "Unaccepted endgame e-mails");
    public static final ModConfigSpec.IntValue ENDGAME_MAX_ACTIVE = value("endgameMaxActive", 3, "Active contracts in endgame");

    public static final ModConfigSpec.IntValue PACKAGER_ITEM_FE =
            value("packagerItemEnergy", 250, "FE per step of packing items");
    public static final ModConfigSpec.IntValue PACKAGER_FLUID_FE =
            value("packagerFluidEnergy", 1000, "FE per tick of packing fluid");
    public static final ModConfigSpec.IntValue DRONE_FE = value("droneTripEnergy", 4000, "FE a drone needs for one trip");

    public static final ModConfigSpec.IntValue PACKAGER_ITEMS = BUILDER
            .comment("Items the packager moves every 4 ticks without an upgrade; each tier doubles it")
            .defineInRange("packagerItemsPerStep", 1, 1, 1000);
    public static final ModConfigSpec.IntValue FLUID_PER_TICK = BUILDER
            .comment("mB per tick for the packager and liquifier without an upgrade; each tier doubles it")
            .defineInRange("fluidPerTick", 50, 1, 100000);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ServerConfig() {
    }
}
