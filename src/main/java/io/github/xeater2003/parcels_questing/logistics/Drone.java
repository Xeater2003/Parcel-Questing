package io.github.xeater2003.parcels_questing.logistics;

import io.github.xeater2003.parcels_questing.ModSounds;
import io.github.xeater2003.parcels_questing.client.ClientScreens;
import io.github.xeater2003.parcels_questing.mail.Shipping;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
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

import java.util.ArrayList;
import java.util.List;

/** Lives on a drone pad. Carries the cargo up, hands it in out of sight and flies back with what wasn't needed.
 * The van and the rocket are the same thing with another way of travelling. */
public class Drone extends Entity {
    public enum State { LANDED, UP, DOWN }

    private static final EntityDataAccessor<Integer> STATE =
            SynchedEntityData.defineId(Drone.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<ItemStack> CARGO =
            SynchedEntityData.defineId(Drone.class, EntityDataSerializers.ITEM_STACK);

    private BlockPos pad = BlockPos.ZERO;
    protected int padTier;
    /** Everything on board; CARGO mirrors the first thing so clients can draw it. */
    private final List<ItemStack> load = new ArrayList<>();
    private boolean humming;

    public Drone(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public Drone(Level level, BlockPos pad) {
        this(Logistics.DRONE.get(), level);
        dock(pad);
    }

    protected Drone dock(BlockPos pad) {
        this.pad = pad.immutable();
        BlockPos spot = parking();
        setPos(spot.getX() + 0.5, restingY(), spot.getZ() + 0.5);
        return this;
    }

    /** The block it stands over: the pad itself, or the middle of a big station. */
    protected BlockPos parking() {
        return pad;
    }

    protected double restingY() {
        return pad.getY() + 0.25;
    }

    /** Above this it is out of the world and hands the cargo in. */
    protected double topY() {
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

    public void take(List<ItemStack> cargo, int tier) {
        load.clear();
        load.addAll(cargo);
        showCargo();
        padTier = tier;
        entityData.set(STATE, State.UP.ordinal());
    }

    public List<ItemStack> load() {
        return load;
    }

    private void showCargo() {
        load.removeIf(ItemStack::isEmpty);
        entityData.set(CARGO, load.isEmpty() ? ItemStack.EMPTY : load.getFirst().copy());
    }

    /** Blocks per tick: heavier cargo is slower, a better pad is faster. */
    public double speed() {
        int weight = cargo().getItem() instanceof StorageItem storage ? storage.tier : 1;
        return 0.1 * (padTier + 1) / weight;
    }

    /** One tick of the way out. True once it is far enough to hand everything in. */
    protected boolean travelOut() {
        setPos(getX(), getY() + speed(), getZ());
        return getY() >= topY();
    }

    /** One tick of the way home. True once it is parked again. */
    protected boolean travelHome() {
        setPos(getX(), Math.max(restingY(), getY() - 0.1 * (padTier + 1)), getZ());
        return getY() <= restingY();
    }

    /** Jumps most of the way home, for the test command. */
    public void hurryHome() {
        setPos(getX(), Math.min(getY(), pad.getY() + 12), getZ());
    }

    /** Trail and sound while it is away, on the client. */
    protected void clientEffects() {
        level().addParticle(ParticleTypes.FLAME, getX(), getY(), getZ(), 0, -0.05, 0);
    }

    private MachineBlockEntity station() {
        return level().getBlockEntity(pad) instanceof MachineBlockEntity machine
                && machine.kind.station() ? machine : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (!landed()) {
                clientEffects();
                // Start the loop; the sound follows the vehicle and stops itself.
                if (!humming) ClientScreens.droneSound(this);
            }
            humming = !landed();
            return;
        }
        MachineBlockEntity station = station();
        // Only one vehicle per station, and none without its station.
        if (station == null || !getUUID().equals(station.drone)) {
            if (tickCount > 1) crash();
            return;
        }
        station.vehicleSeen = blockPosition();
        if (landed()) return;
        if (state() == State.UP) {
            if (travelOut()) deliver(station);
        } else if (travelHome() && unload(station)) {
            entityData.set(STATE, State.LANDED.ordinal());
        }
    }

    /** Hands the cargo in and turns round. */
    public void deliver(MachineBlockEntity station) {
        Contracts team = station.team() == null ? null : Contracts.of(level().getServer(), station.team());
        if (team != null) {
            for (ItemStack stack : load) Shipping.ship(team, stack);
            team.completeFilled();
            showCargo();
        }
        entityData.set(STATE, State.DOWN.ordinal());
    }

    /** Puts what came back into free return slots. True once nothing is left on board. */
    private boolean unload(MachineBlockEntity station) {
        for (int slot = 0; slot < station.items.getSlots() && !load.isEmpty(); slot++) {
            if (station.kind.isReturned(slot) && station.items.getStackInSlot(slot).isEmpty()) {
                station.items.setStackInSlot(slot, load.removeFirst());
            }
        }
        showCargo();
        return load.isEmpty();
    }

    private void crash() {
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
            server.playSound(null, blockPosition(), ModSounds.DRONE_CRASH.get(), SoundSource.BLOCKS, 1, 1.2f);
        }
        load.forEach(stack -> spawnAtLocation(stack.copy()));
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
        load.clear();
        for (Tag t : tag.getList("load", Tag.TAG_COMPOUND)) ItemStack.parse(registryAccess(), t).ifPresent(load::add);
        // Saved before vehicles could carry more than one thing.
        if (tag.contains("cargo")) ItemStack.parse(registryAccess(), tag.getCompound("cargo")).ifPresent(load::add);
        showCargo();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("pad", NbtUtils.writeBlockPos(pad));
        tag.putInt("padTier", padTier);
        tag.putInt("state", entityData.get(STATE));
        ListTag list = new ListTag();
        load.forEach(stack -> list.add(stack.save(registryAccess())));
        tag.put("load", list);
    }
}
