package io.github.xeater2003.parcels_questing.client;

import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import io.github.xeater2003.parcels_questing.ModRegistry;
import io.github.xeater2003.parcels_questing.ParcelsQuesting;
import io.github.xeater2003.parcels_questing.logistics.Logistics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = ParcelsQuesting.MOD_ID, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {
    }

    @SubscribeEvent
    static void screens(RegisterMenuScreensEvent event) {
        event.register(ModRegistry.MAILBOX_MENU.get(), MailboxScreen::new);
        event.register(ModRegistry.PACKAGE_MENU.get(), PackageScreen::new);
        event.register(Logistics.MACHINE_MENU.get(), MachineScreen::new);
    }

    @SubscribeEvent
    static void voices(AddPackFindersEvent event) {
        VoicePack.add(event);
    }

    @SubscribeEvent
    static void start(FMLClientSetupEvent event) {
        NeoForge.EVENT_BUS.addListener(VoicePlayer::tick);
        NeoForge.EVENT_BUS.addListener(ClientScreens::tick);
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Logistics.DRONE.get(), DroneRenderer::new);
        event.registerEntityRenderer(Logistics.VAN.get(), DroneRenderer::new);
        event.registerEntityRenderer(Logistics.ROCKET.get(), DroneRenderer::new);
    }

    /** The textures of liquid energy. */
    @SubscribeEvent
    static void fluids(RegisterClientExtensionsEvent event) {
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return ResourceLocation.fromNamespaceAndPath(ParcelsQuesting.MOD_ID, "block/liquid_energy_still");
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return ResourceLocation.fromNamespaceAndPath(ParcelsQuesting.MOD_ID, "block/liquid_energy_flow");
            }

        }, Logistics.ENERGY_TYPE.get());
    }
}
