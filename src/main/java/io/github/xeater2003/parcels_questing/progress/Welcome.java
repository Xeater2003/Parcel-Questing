package io.github.xeater2003.parcels_questing.progress;

import io.github.xeater2003.parcels_questing.net.Network;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** A player's first join without a party gets the welcome screen. */
public final class Welcome {
    private static final String SEEN = "parcels_questing_welcomed";

    private Welcome() {
    }

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var saved = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (saved.getBoolean(SEEN)) return;
        // Queued, so FTB Teams has set the player up first.
        player.getServer().tell(new net.minecraft.server.TickTask(player.getServer().getTickCount(), () -> {
            if (Teams.partyOf(player).isEmpty() && Network.welcome(player)) {
                saved.putBoolean(SEEN, true);
                player.getPersistentData().put(Player.PERSISTED_NBT_TAG, saved);
            }
        }));
    }
}
