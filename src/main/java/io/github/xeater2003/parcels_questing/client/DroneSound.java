package io.github.xeater2003.parcels_questing.client;

import io.github.xeater2003.parcels_questing.ModSounds;
import io.github.xeater2003.parcels_questing.logistics.Drone;
import io.github.xeater2003.parcels_questing.logistics.Rocket;
import io.github.xeater2003.parcels_questing.logistics.Van;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/** The propeller loop, following its drone until it lands. */
class DroneSound extends AbstractTickableSoundInstance {
    private final Drone drone;

    DroneSound(Drone drone) {
        super(drone instanceof Van ? ModSounds.VAN_DRIVE.get()
                : drone instanceof Rocket ? ModSounds.ROCKET_FLY.get() : ModSounds.DRONE_FLY.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.drone = drone;
        looping = true;
        volume = drone instanceof Rocket ? 1.5f : 0.6f;
        tick();
    }

    @Override
    public void tick() {
        if (drone.isRemoved() || drone.landed()) {
            stop();
            return;
        }
        x = drone.getX();
        y = drone.getY();
        z = drone.getZ();
    }
}
