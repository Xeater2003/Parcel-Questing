package io.github.xeater2003.parcels_questing;

import io.github.xeater2003.parcels_questing.progress.Welcome;
import com.mojang.logging.LogUtils;
import io.github.xeater2003.parcels_questing.command.ParcelsCommands;
import io.github.xeater2003.parcels_questing.data.DataLoader;
import io.github.xeater2003.parcels_questing.progress.Teams;
import io.github.xeater2003.parcels_questing.logistics.Logistics;
import io.github.xeater2003.parcels_questing.mail.Mail;
import io.github.xeater2003.parcels_questing.net.Network;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;

@Mod(ParcelsQuesting.MOD_ID)
public class ParcelsQuesting {
    public static final String MOD_ID = "parcels_questing";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ParcelsQuesting(IEventBus modBus, ModContainer container) {
        ModRegistry.register(modBus);
        Logistics.register(modBus);
        ModTriggers.register(modBus);
        ModSounds.register(modBus);
        NeoForge.EVENT_BUS.addListener(Welcome::onLogin);
        modBus.addListener(Network::register);
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK,
                ModRegistry.COMPUTER_BLOCK_ENTITY.get(), (computer, side) -> computer.energy()));
        container.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        NeoForge.EVENT_BUS.addListener(Mail::tick);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> ParcelsCommands.register(e.getDispatcher()));
        // Tags (including KubeJS ones) and registries are ready once the server has started.
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> DataLoader.load(e.getServer()));
        Teams.registerEvents();
    }
}
