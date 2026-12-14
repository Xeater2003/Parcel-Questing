package io.github.xeater2003.parcels_questing.logistics;

import io.github.xeater2003.parcels_questing.menu.BaseMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/** One menu for the boxes and the three machines. */
public class MachineMenu extends BaseMenu {
    public static final int BOX = -1;
    public static final int MODE_BUTTON = 0;
    /** MachineKind ordinal, or BOX. */
    public final int kind;
    public final ContainerData data;
    private final BlockEntity entity;

    public static void open(ServerPlayer player, BlockEntity entity) {
        int kind = entity instanceof MachineBlockEntity machine ? machine.kind.ordinal() : BOX;
        int size = entity instanceof MachineBlockEntity machine ? machine.items.getSlots()
                : ((BoxBlockEntity) entity).items.getSlots();
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new MachineMenu(id, inv, kind, size, entity),
                entity.getBlockState().getBlock().getName()), buf -> {
            buf.writeVarInt(kind);
            buf.writeVarInt(size);
        });
    }

    public MachineMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, buf.readVarInt(), buf.readVarInt(), null);
    }

    public MachineMenu(int id, Inventory inventory, int kind, int size, BlockEntity entity) {
        super(Logistics.MACHINE_MENU.get(), id);
        this.kind = kind;
        this.entity = entity;
        IItemHandler items = entity instanceof MachineBlockEntity machine ? machine.items
                : entity instanceof BoxBlockEntity box ? box.items : clientItems(kind, size);
        data = entity instanceof MachineBlockEntity machine ? data(machine) : new SimpleContainerData(4);
        if (kind == BOX) {
            int columns = Math.min(9, size == 4 ? 2 : size);
            for (int i = 0; i < size; i++) {
                addSlot(new SlotItemHandler(items, i, 8 + (9 - columns) * 9 + (i % columns) * 18, 22 + (i / columns) * 18));
            }
        } else {
            int[][] at = switch (MachineKind.values()[kind]) {
                case PACKAGER -> new int[][]{{44, 28}, {98, 28}, {150, 54}};
                case LIQUIFIER -> new int[][]{{44, 28}, {116, 28}, {150, 54}};
                case DRONE_PAD -> new int[][]{{62, 28}, {150, 54}, {104, 28}};
                case VAN_GARAGE -> stationSlots(MachineKind.VAN_GARAGE, 2, 40, 96);
                case LAUNCH_PAD -> stationSlots(MachineKind.LAUNCH_PAD, 3, 28, 89);
            };
            for (int i = 0; i < size; i++) addSlot(new SlotItemHandler(items, i, at[i][0], at[i][1]));
        }
        addDataSlots(data);
        addPlayerSlots(inventory, inventoryY(kind, size), -1);
    }

    /** A grid to send and a grid for what comes back, in the block entity's slot order. */
    private static int[][] stationSlots(MachineKind kind, int columns, int sendX, int returnX) {
        int[][] at = new int[kind.slots][];
        // Level with the middle of the grids, in the space to their right.
        at[MachineKind.UPGRADE] = new int[]{150, columns > 2 ? 40 : 31};
        int sent = 0, returned = 0;
        for (int slot = 0; slot < kind.slots; slot++) {
            if (slot == MachineKind.UPGRADE) continue;
            boolean send = kind.isCargo(slot);
            int n = send ? sent++ : returned++;
            at[slot] = new int[]{(send ? sendX : returnX) + n % columns * 18, 22 + n / columns * 18};
        }
        return at;
    }

    public static int inventoryY(int kind, int size) {
        if (kind != BOX) return 90;
        int columns = Math.min(9, size == 4 ? 2 : size);
        return 32 + ((size + columns - 1) / columns) * 18;
    }

    /** What the client checks slots against, so wrong items don't flicker in and out. */
    private static IItemHandler clientItems(int kind, int size) {
        return new ItemStackHandler(size) {
            @Override
            public int getSlotLimit(int slot) {
                return kind == BOX ? 64 : MachineBlockEntity.limit(MachineKind.values()[kind], slot);
            }

            @Override
            public boolean isItemValid(int slot, net.minecraft.world.item.ItemStack stack) {
                return kind == BOX ? BoxBlockEntity.fits(stack)
                        : MachineBlockEntity.accepts(MachineKind.values()[kind], slot, stack);
            }
        };
    }

    /** energy, fluid, liquifier direction, upgrade tier */
    private static ContainerData data(MachineBlockEntity machine) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> machine.energy.getEnergyStored();
                    case 1 -> machine.tank.getFluidAmount();
                    case 2 -> machine.reverse ? 1 : 0;
                    default -> machine.tier();
                };
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return 4;
            }
        };
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button != MODE_BUTTON || !(entity instanceof MachineBlockEntity machine)) return false;
        machine.reverse = !machine.reverse;
        machine.setChanged();
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        if (entity == null) return true;
        BlockPos pos = entity.getBlockPos();
        return !entity.isRemoved() && player.distanceToSqr(pos.getCenter()) < 64;
    }
}
