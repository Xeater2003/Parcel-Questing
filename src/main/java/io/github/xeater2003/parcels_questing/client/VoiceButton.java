package io.github.xeater2003.parcels_questing.client;

import io.github.xeater2003.parcels_questing.data.VoiceInfo;
import net.minecraft.client.gui.GuiGraphics;

import java.util.function.Supplier;

/** Play / Stop for whatever line the screen is showing. Invisible when there is none. */
class VoiceButton extends FlatButton {
    private final Supplier<VoiceInfo> voice;

    VoiceButton(int x, int y, Supplier<VoiceInfo> voice) {
        super(x, y, 52, 14, "Play", Style.PRIMARY, () -> {
            VoiceInfo line = voice.get();
            if (VoicePlayer.isPlaying(line)) VoicePlayer.stop();
            else VoicePlayer.play(line, true);
        });
        this.voice = voice;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
        VoiceInfo line = voice.get();
        VoicePlayer.shown(line);
        active = line.present() && VoicePlayer.available(line);
        if (!line.present()) return;
        setMessage(net.minecraft.network.chat.Component.literal(
                !active ? "No file" : VoicePlayer.isPlaying(line) ? "■ Stop" : "▶ Play"));
        super.renderWidget(g, mouseX, mouseY, partial);
    }
}
