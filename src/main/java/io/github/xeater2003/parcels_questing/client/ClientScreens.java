package io.github.xeater2003.parcels_questing.client;

import io.github.xeater2003.parcels_questing.logistics.Drone;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import io.github.xeater2003.parcels_questing.data.VoiceInfo;
import net.minecraft.network.chat.Component;
import io.github.xeater2003.parcels_questing.ModRegistry;
import io.github.xeater2003.parcels_questing.net.ComputerState;
import io.github.xeater2003.parcels_questing.net.ContractView;
import io.github.xeater2003.parcels_questing.net.Network;
import net.minecraft.client.Minecraft;

import java.util.List;

/** The doors from common code into client code. */
public final class ClientScreens {
    private ClientScreens() {
    }

    public static void contracts(List<ContractView> contracts) {
        Minecraft.getInstance().setScreen(new ContractScreen(contracts));
    }

    public static void reply(Network.OpenReply reply) {
        Minecraft.getInstance().setScreen(new ReplyScreen(reply));
    }

    public static void letter(ModRegistry.LetterData letter) {
        Minecraft.getInstance().setScreen(new LetterScreen(letter));
    }

    /** Opens the computer, or refreshes it if it is already open. */
    public static void computer(ComputerState state) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof ComputerScreen screen) screen.update(state);
        else minecraft.setScreen(new ComputerScreen(state));
    }

    private static boolean welcomePending;

    /** Opened once nothing else is on screen, so the loading screen doesn't swallow it. */
    public static void welcome() {
        welcomePending = true;
    }

    static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (welcomePending && minecraft.screen == null && minecraft.player != null) {
            welcomePending = false;
            minecraft.setScreen(new WelcomeScreen());
        }
    }

    public static void droneSound(Drone drone) {
        Minecraft.getInstance().getSoundManager().play(new DroneSound(drone));
    }

    public static void voice(VoiceInfo voice) {
        if (!VoicePlayer.available(voice)) {
            Minecraft.getInstance().gui.getChat().addMessage(Component.literal(
                    "No sound file voices/" + voice.line() + ".ogg (press F3+T after adding files)"));
        }
        VoicePlayer.play(voice, false);
    }

    public static void toast(Network.Toast toast) {
        Minecraft.getInstance().getToasts().addToast(new TraderToast(toast));
        VoicePlayer.play(toast.voice(), false);
    }
}
