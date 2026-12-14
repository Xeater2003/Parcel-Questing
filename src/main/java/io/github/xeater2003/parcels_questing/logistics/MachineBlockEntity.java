package io.github.xeater2003.parcels_questing.logistics;

import io.github.xeater2003.parcels_questing.ServerConfig;
import io.github.xeater2003.parcels_questing.block.TeamBlock;
import io.github.xeater2003.parcels_questing.block.TeamBlockEntity;
import io.github.xeater2003.parcels_questing.item.PackageItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** The machines and vehicle stations: some slots, a tank and a 16,000 FE buffer. */
public class MachineBlockEntity extends TeamBlockEntity {
    public static final int CAPACITY = 16000;

    public static class Buffer extends EnergyStorage {
        Buffer(Runnable changed) {
            super(CAPACITY, CAPACITY, CAPACITY);
            this.changed = changed;
        }

        private final Runnable changed;

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            int moved = super.receiveEnergy(amount, simulate);
            if (moved > 0 && !simulate) changed.run();
            return moved;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            int moved = super.extractEnergy(amount, simulate);
            if (moved > 0 && !simulate) changed.run();
            return moved;
        }
    }

    public final MachineKind kind;
    public final ItemStackHandler items;
    public final Buffer energy = new Buffer(this::setChanged);
    public final FluidTank tank = new FluidTank(CAPACITY) {
        @Override
        public boolean isFluidValid(FluidStack stack) {
            // The liquifier only handles liquid energy.
            return kind != MachineKind.LIQUIFIER || stack.getFluid() == Logistics.ENERGY.get();
        }

        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    /** Liquifier only: true turns liquid back into FE. */
    public boolean reverse;
    public UUID drone;
    /** Where the vehicle last ticked, so one that drove out of the loaded area isn't replaced. */
    public BlockPos vehicleSeen;
    /** Ticks since the cargo last changed. */
    private int settled;
    private int ticks;

    public MachineBlockEntity(BlockPos pos, BlockState state) {
        super(Logistics.MACHINE_ENTITY.get(), pos, state);
        kind = ((MachineBlock) state.getBlock()).kind;
        items = new ItemStackHandler(kind.slots) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return accepts(kind, slot, stack);
            }

            @Override
            public int getSlotLimit(int slot) {
                return limit(kind, slot);
            }

            @Override
            protected int getStackLimit(int slot, ItemStack stack) {
                return Math.min(limit(kind, slot), super.getStackLimit(slot, stack));
            }

            @Override
            protected void onContentsChanged(int slot) {
                if (kind.isCargo(slot)) settled = 0;
                setChanged();
            }
        };
    }

    /** A drone carries one thing: a single item, or one box or package with more inside. */
    public static int limit(MachineKind kind, int slot) {
        return kind.isCargo(slot) ? 1 : 64;
    }

    public static boolean accepts(MachineKind kind, int slot, ItemStack stack) {
        boolean upgrade = stack.getItem() instanceof UpgradeItem;
        return switch (kind) {
            case PACKAGER -> slot == 0 ? BoxBlockEntity.fits(stack)
                    : slot == 1 ? stack.getItem() instanceof StorageItem : upgrade;
            case LIQUIFIER -> slot == 0 ? stack.getCapability(Capabilities.EnergyStorage.ITEM) != null
                    : slot == 1 ? stack.getCapability(Capabilities.FluidHandler.ITEM) != null : upgrade;
            // Returned slots only give back what a delivery didn't need.
            case DRONE_PAD, VAN_GARAGE, LAUNCH_PAD -> kind.isCargo(slot) || slot == MachineKind.UPGRADE && upgrade;
        };
    }

    public int tier() {
        ItemStack stack = items.getStackInSlot(kind.station() ? MachineKind.UPGRADE : 2);
        return stack.getItem() instanceof UpgradeItem upgrade ? upgrade.tier : 0;
    }

    /** mB (or FE) per tick; each upgrade tier doubles it. */
    private int fluidRate() {
        return ServerConfig.FLUID_PER_TICK.get() << tier();
    }

    public boolean hasSky() {
        BlockPos open = kind == MachineKind.LAUNCH_PAD
                ? StationPart.middle(worldPosition, getBlockState().getValue(TeamBlock.FACING)) : worldPosition;
        return level.canSeeSky(open.above());
    }

    /** For hoppers and pipes: they can't pull a box out of the packager until it is full. */
    public IItemHandler automation() {
        return new IItemHandler() {
            @Override
            public int getSlots() {
                return items.getSlots();
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                return items.getStackInSlot(slot);
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return items.insertItem(slot, stack, simulate);
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                boolean allowed = switch (kind) {
                    case PACKAGER -> slot == 1 && full(items.getStackInSlot(1));
                    case LIQUIFIER -> slot < 2;
                    case DRONE_PAD, VAN_GARAGE, LAUNCH_PAD -> kind.isReturned(slot);
                };
                return allowed ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
            }

            @Override
            public int getSlotLimit(int slot) {
                return items.getSlotLimit(slot);
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return items.isItemValid(slot, stack);
            }
        };
    }

    private static boolean full(ItemStack box) {
        if (!(box.getItem() instanceof StorageItem storage)) return false;
        if (storage.isBarrel()) {
            return box.getOrDefault(Logistics.FLUID_CONTENT.get(), SimpleFluidContent.EMPTY).getAmount()
                    >= Logistics.BARREL_MB[storage.tier - 1];
        }
        List<ItemStack> contents = PackageItem.contents(box);
        return contents.size() >= Logistics.BOX_STACKS[storage.tier - 1]
                && contents.stream().allMatch(s -> s.getCount() >= s.getMaxStackSize());
    }

    void serverTick() {
        ticks++;
        switch (kind) {
            case PACKAGER -> pack();
            case LIQUIFIER -> liquify();
            case DRONE_PAD, VAN_GARAGE, LAUNCH_PAD -> launch();
        }
    }

    // --- packager ---

    private void pack() {
        ItemStack target = items.getStackInSlot(1);
        if (!(target.getItem() instanceof StorageItem storage)) return;
        if (storage.isBarrel()) packFluid(target, storage);
        else if (ticks % 4 == 0) packItems(target, storage);
    }

    private void packItems(ItemStack box, StorageItem storage) {
        ItemStack source = items.getStackInSlot(0);
        int cost = ServerConfig.PACKAGER_ITEM_FE.get();
        if (source.isEmpty() || energy.getEnergyStored() < cost) return;
        var inside = new ItemStackHandler(Logistics.BOX_STACKS[storage.tier - 1]);
        List<ItemStack> contents = PackageItem.contents(box);
        for (int i = 0; i < Math.min(contents.size(), inside.getSlots()); i++) inside.setStackInSlot(i, contents.get(i));
        ItemStack moving = source.copyWithCount(Math.min(source.getCount(), ServerConfig.PACKAGER_ITEMS.get() << tier()));
        int moved = moving.getCount() - ItemHandlerHelper.insertItemStacked(inside, moving, false).getCount();
        if (moved == 0) return;
        List<ItemStack> packed = new ArrayList<>();
        for (int i = 0; i < inside.getSlots(); i++) packed.add(inside.getStackInSlot(i));
        ItemStack updated = box.copy();
        PackageItem.setContents(updated, packed);
        items.setStackInSlot(1, updated);
        items.extractItem(0, moved, false);
        energy.extractEnergy(cost, false);
    }

    private void packFluid(ItemStack barrel, StorageItem storage) {
        int cost = ServerConfig.PACKAGER_FLUID_FE.get();
        if (tank.isEmpty() || energy.getEnergyStored() < cost) return;
        FluidStack inside = barrel.getOrDefault(Logistics.FLUID_CONTENT.get(), SimpleFluidContent.EMPTY).copy();
        if (!inside.isEmpty() && !FluidStack.isSameFluidSameComponents(inside, tank.getFluid())) return;
        int room = Logistics.BARREL_MB[storage.tier - 1] - inside.getAmount();
        int moving = Math.min(room, fluidRate());
        if (moving <= 0) return;
        FluidStack taken = tank.drain(moving, IFluidHandler.FluidAction.EXECUTE);
        ItemStack updated = barrel.copy();
        updated.set(Logistics.FLUID_CONTENT.get(),
                SimpleFluidContent.copyOf(taken.copyWithAmount(inside.getAmount() + taken.getAmount())));
        items.setStackInSlot(1, updated);
        energy.extractEnergy(cost, false);
    }

    // --- liquifier ---

    private void liquify() {
        int rate = fluidRate();
        ItemStack battery = items.getStackInSlot(0);
        var cell = battery.getCapability(Capabilities.EnergyStorage.ITEM);
        if (!reverse) {
            if (cell != null) cell.extractEnergy(energy.receiveEnergy(cell.extractEnergy(rate, true), false), false);
            int amount = Math.min(rate, energy.getEnergyStored());
            amount = tank.fill(new FluidStack(Logistics.ENERGY.get(), amount), IFluidHandler.FluidAction.EXECUTE);
            energy.extractEnergy(amount, false);
        } else {
            int amount = Math.min(rate, Math.min(tank.getFluidAmount(), CAPACITY - energy.getEnergyStored()));
            tank.drain(amount, IFluidHandler.FluidAction.EXECUTE);
            energy.receiveEnergy(amount, false);
            if (cell != null) energy.extractEnergy(cell.receiveEnergy(energy.extractEnergy(rate, true), false), false);
        }
        useContainer(rate);
    }

    /** Fills the container from the tank, or empties it into the tank when reversed. */
    private void useContainer(int rate) {
        ItemStack stack = items.getStackInSlot(1);
        if (stack.isEmpty() || ticks % 5 != 0) return;
        // Buckets only move in one go, so containers are not limited by the rate.
        var result = reverse
                ? FluidUtil.tryEmptyContainer(stack, tank, Math.max(rate * 5, 1000), null, true)
                : FluidUtil.tryFillContainer(stack, tank, Math.max(rate * 5, 1000), null, true);
        if (result.isSuccess()) items.setStackInSlot(1, result.getResult());
    }

    // --- vehicle stations ---

    public int tripEnergy() {
        return ServerConfig.DRONE_FE.get() * switch (kind) {
            case VAN_GARAGE -> 2;
            case LAUNCH_PAD -> 4;
            default -> 1;
        };
    }

    public boolean isEmpty() {
        for (int slot = 0; slot < items.getSlots(); slot++) {
            if (!items.getStackInSlot(slot).isEmpty()) return false;
        }
        return true;
    }

    /** What the screen should warn about, or null. */
    public String problem() {
        if (kind == MachineKind.VAN_GARAGE) {
            return Road.from(level, worldPosition, getBlockState().getValue(TeamBlock.FACING)).size() < Road.SHORTEST
                    ? "The van needs at least " + Road.SHORTEST + " blocks of road in front of the garage" : null;
        }
        return hasSky() ? null : "It has no access to the sky";
    }

    private Drone newVehicle() {
        return switch (kind) {
            case VAN_GARAGE -> new Van(level, worldPosition);
            case LAUNCH_PAD -> new Rocket(level, worldPosition);
            default -> new Drone(level, worldPosition);
        };
    }

    private void launch() {
        settled++;
        if (ticks % 10 != 0 || !(level instanceof ServerLevel server)) return;
        if (kind != MachineKind.VAN_GARAGE && !hasSky()) return;
        Drone mine = drone != null && server.getEntity(drone) instanceof Drone d && !d.isRemoved() ? d : null;
        if (mine == null) {
            // Wait a moment after loading, so a saved vehicle has a chance to appear.
            if (ticks < 40 || vehicleSeen != null && !server.isPositionEntityTicking(vehicleSeen)) return;
            mine = newVehicle();
            server.addFreshEntity(mine);
            drone = mine.getUUID();
            vehicleSeen = null;
            setChanged();
            return;
        }
        int cost = tripEnergy();
        if (team() == null || !mine.landed() || energy.getEnergyStored() < cost) return;
        int waiting = 0;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            if (kind.isCargo(slot) && !items.getStackInSlot(slot).isEmpty()) waiting++;
        }
        // With room for more, it waits until nothing has been added for five seconds.
        if (waiting == 0 || waiting < kind.cargo && settled < 100) return;
        if (mine instanceof Van van) {
            var road = Road.from(level, worldPosition, getBlockState().getValue(TeamBlock.FACING));
            if (road.size() < Road.SHORTEST) return;
            van.follow(road);
        }
        List<ItemStack> cargo = new ArrayList<>();
        for (int slot = 0; slot < items.getSlots(); slot++) {
            if (kind.isCargo(slot) && !items.getStackInSlot(slot).isEmpty()) cargo.add(items.extractItem(slot, 1, false));
        }
        energy.extractEnergy(cost, false);
        mine.take(cargo, tier());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
        tag.putInt("energy", energy.getEnergyStored());
        tag.putBoolean("reverse", reverse);
        if (drone != null) tag.putUUID("drone", drone);
        if (vehicleSeen != null) tag.putLong("vehicleSeen", vehicleSeen.asLong());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("items"));
        tank.readFromNBT(registries, tag.getCompound("tank"));
        energy.deserializeNBT(registries, net.minecraft.nbt.IntTag.valueOf(tag.getInt("energy")));
        reverse = tag.getBoolean("reverse");
        drone = tag.hasUUID("drone") ? tag.getUUID("drone") : null;
        vehicleSeen = tag.contains("vehicleSeen") ? BlockPos.of(tag.getLong("vehicleSeen")) : null;
    }
}
