package io.github.xeater2003.parcels_questing.test;

import io.github.xeater2003.parcels_questing.ModRegistry;
import io.github.xeater2003.parcels_questing.block.BulletinBoardBlock;
import io.github.xeater2003.parcels_questing.block.MailboxBlock;
import io.github.xeater2003.parcels_questing.block.TeamBlockEntity;
import io.github.xeater2003.parcels_questing.data.Contract;
import io.github.xeater2003.parcels_questing.data.QuestData;
import io.github.xeater2003.parcels_questing.item.ContractItem;
import io.github.xeater2003.parcels_questing.item.PackageItem;
import io.github.xeater2003.parcels_questing.mail.Mail;
import io.github.xeater2003.parcels_questing.menu.MailboxMenu;
import io.github.xeater2003.parcels_questing.menu.PackageMenu;
import io.github.xeater2003.parcels_questing.progress.ProgressData;
import io.github.xeater2003.parcels_questing.progress.TeamProgress;
import io.github.xeater2003.parcels_questing.progress.Teams;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** Phase 2: blocks, packages, envelopes, the morning hand-in and rewards. */
final class MailLoop {
    private MailLoop() {
    }

    private static Contract quest(String name) {
        return QuestData.get().contracts().values().stream().filter(c -> c.name().equals(name)).findFirst().orElseThrow();
    }

    private static List<ItemStack> mail(TeamProgress team) {
        return team.inbox.getItems().stream().filter(s -> !s.isEmpty()).toList();
    }

    static void run(GameTestHelper helper, ServerPlayer player, Runnable then) {
        var server = player.getServer();
        var level = helper.getLevel();
        var teamId = Teams.partyOf(player).orElseThrow().getId();
        TeamProgress team = ProgressData.get(server).teams().get(teamId);

        helper.assertTrue(player.getInventory().contains(new ItemStack(ModRegistry.MAILBOX_ITEM.get())), "blocks given");
        helper.assertTrue(mail(team).size() == 1 && PackageItem.contents(mail(team).getFirst()).size() == 2, "starter kit");

        // Blocks remember the team that placed them.
        BlockPos post = helper.absolutePos(new BlockPos(0, 1, 0));
        BlockPos box = post.above();
        level.setBlockAndUpdate(post, ModRegistry.MAILBOX_POST.get().defaultBlockState());
        level.setBlockAndUpdate(box, ModRegistry.MAILBOX.get().defaultBlockState());
        level.getBlockState(box).getBlock().setPlacedBy(level, box, level.getBlockState(box), player, ItemStack.EMPTY);
        helper.assertTrue(teamId.equals(((TeamBlockEntity) level.getBlockEntity(box)).team()), "mailbox claimed");
        player.teleportTo(box.getX() + 0.5, box.getY(), box.getZ() + 0.5);
        var menu = new MailboxMenu(1, player.getInventory(), team, level, box);
        helper.assertTrue(menu.stillValid(player) && !menu.getSlot(0).mayPlace(new ItemStack(Items.DIRT)), "inbox is take-only");

        // Accepting: an envelope arrives, the contract inside is accepted at the board.
        Contract dirt = quest("A Dirt Snack");
        team.inbox.clearContent();
        CommandGameTest.run(player, "parcels quest offer \"A Dirt Snack\"", true);
        helper.assertTrue(Mail.hasEnvelope(team, dirt.id()), "envelope delivered");
        var contracts = io.github.xeater2003.parcels_questing.progress.Contracts.of(server, Teams.partyOf(player).orElseThrow());
        helper.assertTrue(!contracts.blockers(dirt).isEmpty(), "not offered twice");
        helper.assertTrue(!Mail.offerRandom(contracts, false), "only one envelope at a time");
        ItemStack contract = PackageItem.contents(mail(team).getFirst()).getFirst();
        BulletinBoardBlock.accept(contracts, player, contract, contract.get(ModRegistry.CONTRACT_REF.get()));
        helper.assertTrue(contract.isEmpty() && team.active.containsKey(dirt.id()), "accepted");
        team.inbox.clearContent();
        CommandGameTest.run(player, "parcels tick offer", true);
        helper.assertTrue(mail(team).size() == 1, "tick offer sends an envelope");

        // Using a stack of envelopes must leave one in the hand, not merge the rest back onto it.
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModRegistry.PARCEL.get(), 4));
        try {
            ModRegistry.PARCEL.get().use(level, player, InteractionHand.MAIN_HAND);
        } catch (UnsupportedOperationException expected) {
            // The test player has no client to open the screen on; the split happens before that.
        }
        helper.assertTrue(player.getMainHandItem().getCount() == 1
                && player.getInventory().countItem(ModRegistry.PARCEL.get()) == 4, "one parcel split off");

        // Filling and sealing a parcel through its menu.
        player.getInventory().clearContent();
        ItemStack parcel = new ItemStack(ModRegistry.PARCEL.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, parcel);
        var packing = new PackageMenu(2, player.getInventory(), parcel, InteractionHand.MAIN_HAND, 5, 0);
        packing.getSlot(0).set(new ItemStack(Items.DIRT, 3));
        helper.assertTrue(packing.clickMenuButton(player, PackageMenu.SEAL_BUTTON), "seals");
        ItemStack sealed = player.getMainHandItem();
        helper.assertTrue(sealed.is(ModRegistry.SEALED_PARCEL.get()) && PackageItem.contents(sealed).getFirst().getCount() == 3,
                "sealed with contents");

        // Hand-in takes only what is needed, and the reward comes back.
        team.inbox.clearContent();
        team.outbox.setItem(0, sealed.copy());
        CommandGameTest.run(player, "parcels tick mail", true);
        helper.assertTrue(team.completed.containsKey(dirt.id()), "dirt contract done");
        helper.assertTrue(PackageItem.contents(team.outbox.getItem(0)).getFirst().getCount() == 2, "overflow stays");
        helper.assertTrue(mail(team).stream().anyMatch(s -> PackageItem.contents(s).stream()
                .anyMatch(i -> i.is(Items.SAND))), "reward parcel");

        // Tags, loose items and partial progress.
        team.outbox.clearContent();
        Contract wood = quest("Woodworking");
        CommandGameTest.run(player, "parcels quest give Woodworking", true);
        team.outbox.setItem(0, new ItemStack(Items.OAK_LOG, 10));
        CommandGameTest.run(player, "parcels tick mail", true);
        helper.assertTrue(team.active.get(wood.id()).progress(wood)[0] == 10, "partial progress");

        // A letter travels with the rewards.
        team.inbox.clearContent();
        Contract letterTest = new Contract(wood.id(), wood.name(), "", wood.trader(), 0, List.of(), false, 0, 0,
                wood.wants(), List.of(), "Thank you!", null, null);
        Mail.sendRewards(team, letterTest, server.registryAccess());
        helper.assertTrue(mail(team).getFirst().is(ModRegistry.SEALED_ENVELOPE.get()), "letter alone is an envelope");

        // Saving keeps the mailbox.
        team.outbox.setItem(3, new ItemStack(Items.BIRCH_LOG, 10));
        String backup = "mail_" + System.currentTimeMillis();
        CommandGameTest.run(player, "parcels backup " + backup, true);
        CommandGameTest.run(player, "parcels load " + backup, true);
        TeamProgress loaded = ProgressData.get(server).teams().get(teamId);
        helper.assertTrue(loaded.outbox.getItem(3).getCount() == 10 && mail(loaded).size() == 1, "mailbox survives saving");

        // The next morning the outbox is emptied by itself.
        helper.runAfterDelay(25, () -> {
            CommandGameTest.run(player, "time add 24000", true);
            helper.runAfterDelay(25, () -> {
                helper.assertTrue(loaded.completed.containsKey(wood.id()), "morning hand-in");
                helper.assertTrue(loaded.outbox.getItem(3).getCount() == 4, "4 logs left over");
                helper.assertTrue(level.getBlockState(box).getValue(MailboxBlock.HAS_MAIL), "flag is up");
                then.run();
            });
        });
    }
}
