package io.github.xeater2003.parcels_questing.menu;

import io.github.xeater2003.parcels_questing.ModRegistry;
import io.github.xeater2003.parcels_questing.mail.Mail;
import io.github.xeater2003.parcels_questing.progress.TeamProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class MailboxMenu extends BaseMenu {
    private final ContainerData countdown;
    private final ServerLevel level;
    private final BlockPos pos;

    public MailboxMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(TeamProgress.INBOX_SLOTS), new SimpleContainer(TeamProgress.OUTBOX_SLOTS),
                new SimpleContainerData(1), null, null);
    }

    public MailboxMenu(int id, Inventory inventory, TeamProgress team, ServerLevel level, BlockPos pos) {
        this(id, inventory, team.inbox, team.outbox, new ContainerData() {
            @Override
            public int get(int index) {
                return Mail.ticksUntilHandIn(level.getServer());
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return 1;
            }
        }, level, pos);
    }

    private MailboxMenu(int id, Inventory inventory, Container inbox, Container outbox, ContainerData countdown,
                        ServerLevel level, BlockPos pos) {
        super(ModRegistry.MAILBOX_MENU.get(), id);
        this.countdown = countdown;
        firstInsertSlot = inbox.getContainerSize();
        this.level = level;
        this.pos = pos;
        for (int i = 0; i < inbox.getContainerSize(); i++) {
            addSlot(new Slot(inbox, i, 8 + (i % 9) * 18, 30 + (i / 9) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
        for (int i = 0; i < outbox.getContainerSize(); i++) {
            addSlot(new Slot(outbox, i, 8 + i * 18, 80));
        }
        addDataSlots(countdown);
        addPlayerSlots(inventory, 116, -1);
    }

    public int ticksLeft() {
        return countdown.get(0);
    }

    @Override
    public boolean stillValid(Player player) {
        return level == null || level.getBlockState(pos).is(ModRegistry.MAILBOX.get())
                && player.distanceToSqr(pos.getCenter()) < 64;
    }
}
