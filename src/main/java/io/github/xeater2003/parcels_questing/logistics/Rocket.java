package io.github.xeater2003.parcels_questing.logistics;

import io.github.xeater2003.parcels_questing.block.TeamBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Stands on a launch pad: slow off the ground, then very fast, and weight doesn't matter. */
public class Rocket extends Drone {
    private double velocity;

    public Rocket(EntityType<?> type, Level level) {
        super(type, level);
    }

    public Rocket(Level level, BlockPos pad) {
        super(Logistics.ROCKET.get(), level);
        dock(pad);
    }

    @Override
    protected BlockPos parking() {
        var state = level().getBlockState(pad());
        return state.hasProperty(TeamBlock.FACING) ? StationPart.middle(pad(), state.getValue(TeamBlock.FACING)) : pad();
    }

    @Override
    protected double restingY() {
        return pad().getY() + 3 / 16.0;
    }

    @Override
    public double speed() {
        return 0.6 * (padTier + 1);
    }

    @Override
    protected boolean travelOut() {
        velocity = Math.min(speed(), velocity + 0.012 * (padTier + 1));
        setPos(getX(), getY() + velocity, getZ());
        return getY() >= topY();
    }

    @Override
    protected boolean travelHome() {
        velocity = 0;
        // Brakes on the way down and settles gently.
        double fall = Math.clamp((getY() - restingY()) * 0.05, 0.06, speed());
        setPos(getX(), Math.max(restingY(), getY() - fall), getZ());
        return getY() <= restingY();
    }

    @Override
    protected void clientEffects() {
        for (int i = 0; i < 4; i++) {
            double dx = (random.nextDouble() - 0.5) * 1.4, dz = (random.nextDouble() - 0.5) * 1.4;
            level().addParticle(ParticleTypes.FLAME, getX() + dx, getY(), getZ() + dz, 0, -0.25, 0);
            level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX() + dx, getY() - 0.3, getZ() + dz, dx / 3, -0.02, dz / 3);
        }
    }
}
