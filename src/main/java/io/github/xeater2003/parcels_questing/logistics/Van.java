package io.github.xeater2003.parcels_questing.logistics;

import io.github.xeater2003.parcels_questing.block.TeamBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Drives out of its garage along the road, hands everything in at the end and drives back. */
public class Van extends Drone {
    private final List<Vec3> route = new ArrayList<>();
    private int next;

    public Van(EntityType<?> type, Level level) {
        super(type, level);
    }

    public Van(Level level, BlockPos garage) {
        super(Logistics.VAN.get(), level);
        dock(garage);
    }

    @Override
    protected BlockPos parking() {
        var state = level().getBlockState(pad());
        return state.hasProperty(TeamBlock.FACING) ? StationPart.middle(pad(), state.getValue(TeamBlock.FACING)) : pad();
    }

    /** On the garage floor. */
    @Override
    protected double restingY() {
        return pad().getY() + 2 / 16.0;
    }

    /** The road as it was when the van left. */
    public void follow(List<BlockPos> road) {
        route.clear();
        // Out of the garage through the middle of its front edge.
        for (BlockPos pos : new BlockPos[]{parking(), pad()}) {
            route.add(new Vec3(pos.getX() + 0.5, restingY(), pos.getZ() + 0.5));
        }
        for (BlockPos pos : road) route.add(new Vec3(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5));
        next = 1;
    }

    @Override
    public double speed() {
        return 0.2 * (padTier + 1);
    }

    private boolean drive(int direction) {
        double left = speed();
        while (left > 0 && next >= 0 && next < route.size()) {
            Vec3 to = route.get(next).subtract(position());
            double distance = to.length();
            if (to.horizontalDistanceSqr() > 1.0e-4) {
                // The cab faces where it is going, also on the way back.
                setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
            }
            if (distance <= left) {
                setPos(route.get(next));
                left -= distance;
                next += direction;
            } else {
                Vec3 step = to.scale(left / distance);
                setPos(getX() + step.x, getY() + step.y, getZ() + step.z);
                left = 0;
            }
        }
        return next < 0 || next >= route.size();
    }

    @Override
    protected boolean travelOut() {
        if (!drive(1)) return false;
        next = route.size() - 2;
        return true;
    }

    @Override
    protected boolean travelHome() {
        if (!drive(-1)) return false;
        next = 0;
        return true;
    }

    @Override
    public void hurryHome() {
        // Halfway back, for the test command.
        int half = route.size() / 2;
        if (half > 0 && half < route.size()) {
            setPos(route.get(half));
            next = half - 1;
        }
    }

    @Override
    protected void clientEffects() {
        if (tickCount % 3 != 0) return;
        double yaw = Math.toRadians(getYRot());
        level().addParticle(ParticleTypes.SMOKE, getX() + Math.sin(yaw), getY() + 0.25, getZ() - Math.cos(yaw), 0, 0.01, 0);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        route.clear();
        long[] saved = tag.getLongArray("route");
        for (int i = 0; i + 2 < saved.length; i += 3) {
            route.add(new Vec3(Double.longBitsToDouble(saved[i]), Double.longBitsToDouble(saved[i + 1]),
                    Double.longBitsToDouble(saved[i + 2])));
        }
        next = Math.clamp(tag.getInt("next"), 0, Math.max(0, route.size() - 1));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putLongArray("route", route.stream().flatMapToLong(point -> java.util.stream.LongStream.of(
                Double.doubleToLongBits(point.x), Double.doubleToLongBits(point.y), Double.doubleToLongBits(point.z))).toArray());
        tag.putInt("next", next);
    }
}
