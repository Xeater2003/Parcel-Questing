package io.github.xeater2003.parcels_questing.logistics;

import io.github.xeater2003.parcels_questing.ModSounds;
import io.github.xeater2003.parcels_questing.client.ClientScreens;
import io.github.xeater2003.parcels_questing.mail.Shipping;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Lives on a drone pad. Carries the cargo up, hands it in out of sight and flies back with what wasn't needed. */
public class Drone extends Entity {
    public enum State { LANDED, UP, DOWN }

    private static final EntityDataAccessor<Integer> STATE =
            SynchedEntityData.defineId(Drone.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<ItemStack> CARGO =
            SynchedEntityData.defineId(Drone.class, EntityDataSerializers.ITEM_STACK);

    private BlockPos pad = BlockPos.ZERO;
    private int padTier;
    private boolean humming;

    public Drone(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public Drone(Level level, BlockPos pad) {
        this(Logistics.DRONE.get(), level);
        this.pad = pad.immutable();
        setPos(pad.getX() + 0.5, restingY(), pad.getZ() + 0.5);
    }

    private double restingY() {
        return pad.getY() + 0.25;
    }

    /** Above this it is out of the world and hands the cargo in. */
    private double topY() {
        return level().getMaxBuildHeight() + pad.getY();
    }

    public State state() {
        return State.values()[entityData.get(STATE)];
    }

    public boolean landed() {
        return state() == State.LANDED;
    }

    public ItemStack cargo() {
        return entityData.get(CARGO);
    }

    public BlockPos pad() {
        return pad;
    }

    public void take(ItemStack cargo, int tier) {
        entityData.set(CARGO, cargo);
        padTier = tier;
        entityData.set(STATE, State.UP.ordinal());
    }

    /** Blocks per tick: heavier cargo is slower, a better pad is faster. */
    public double speed() {
        int weight = cargo().getItem() instanceof StorageItem storage ? storage.tier : 1;
        return 0.1 * (padTier + 1) / weight;
    }

    private MachineBlockEntity station() {
        return level().getBlockEntity(pad) instanceof MachineBlockEntity machine
                && machine.kind == MachineKind.DRONE_PAD ? machine : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (!landed()) {
                level().addParticle(ParticleTypes.FLAME, getX(), getY(), getZ(), 0, -0.05, 0);
                // Start the propeller loop; the sound follows the drone and stops itself.
                if (!humming) ClientScreens.droneSound(this);
            }
            humming = !landed();
            return;
        }
        MachineBlockEntity station = station();
        // Only one drone per pad, and none without its pad.
        if (station == null || !getUUID().equals(station.drone)) {
            if (tickCount > 1) crash();
            return;
        }
        if (landed()) return;
        if (state() == State.UP) {
            setPos(getX(), getY() + speed(), getZ());
            if (getY() >= topY()) deliver(station);
        } else {
            setPos(getX(), Math.max(restingY(), getY() - 0.1 * (padTier + 1)), getZ());
            if (getY() <= restingY() && unload(station)) entityData.set(STATE, State.LANDED.ordinal());
        }
    }

    /** Hands the cargo in and turns round. */
    public void deliver(MachineBlockEntity station) {
        Contracts team = station.team() == null ? null : Contracts.of(level().getServer(), station.team());
        if (team != null) {
            ItemStack cargo = cargo().copy();
            Shipping.ship(team, cargo);
            team.completeFilled();
            entityData.set(CARGO, cargo);
        }
        entityData.set(STATE, State.DOWN.ordinal());
    }

    private boolean unload(MachineBlockEntity station) {
        if (cargo().isEmpty()) return true;
        if (!station.items.getStackInSlot(2).isEmpty()) return false;
        station.items.setStackInSlot(2, cargo().copy());
        entityData.set(CARGO, ItemStack.EMPTY);
        return true;
    }

    private void crash() {
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
            server.playSound(null, blockPosition(), ModSounds.DRONE_CRASH.get(), SoundSource.BLOCKS, 1, 1.2f);
        }
        if (!cargo().isEmpty()) spawnAtLocation(cargo().copy());
        discard();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STATE, 0);
        builder.define(CARGO, ItemStack.EMPTY);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        pad = NbtUtils.readBlockPos(tag, "pad").orElse(BlockPos.ZERO);
        padTier = tag.getInt("padTier");
        entityData.set(STATE, tag.getInt("state"));
        entityData.set(CARGO, ItemStack.parseOptional(registryAccess(), tag.getCompound("cargo")));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("pad", NbtUtils.writeBlockPos(pad));
        tag.putInt("padTier", padTier);
        tag.putInt("state", entityData.get(STATE));
        if (!cargo().isEmpty()) tag.put("cargo", cargo().save(registryAccess()));
    }
}
