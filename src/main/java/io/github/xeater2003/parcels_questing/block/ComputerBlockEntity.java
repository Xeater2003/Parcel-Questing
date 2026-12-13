package io.github.xeater2003.parcels_questing.block;

import io.github.xeater2003.parcels_questing.ModRegistry;
import io.github.xeater2003.parcels_questing.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.EnergyStorage;

/** A team block with a 16,000 FE buffer that drains while there is anything in it. */
public class ComputerBlockEntity extends TeamBlockEntity {
    public static final int CAPACITY = 16000;

    private static class Buffer extends EnergyStorage {
        Buffer() {
            super(CAPACITY, 1000, 0);
        }

        void set(int amount) {
            energy = Math.clamp(amount, 0, capacity);
        }
    }

    private final Buffer energy = new Buffer();
    private int ticks;

    public ComputerBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.COMPUTER_BLOCK_ENTITY.get(), pos, state);
    }

    public EnergyStorage energy() {
        return energy;
    }

    public void fill() {
        energy.set(CAPACITY);
        setChanged();
    }

    public boolean powered() {
        return energy.getEnergyStored() > 0;
    }

    void serverTick() {
        if (++ticks % 20 == 0 && powered()) {
            energy.set(energy.getEnergyStored() - ServerConfig.COMPUTER_ENERGY.get());
            setChanged();
        }
        if (getBlockState().getValue(ComputerBlock.ON) != powered()) {
            level.setBlockAndUpdate(worldPosition, getBlockState().setValue(ComputerBlock.ON, powered()));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", energy.getEnergyStored());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.set(tag.getInt("energy"));
    }
}
