package io.github.xeater2003.parcels_questing.test;

import io.github.xeater2003.parcels_questing.ModRegistry;
import io.github.xeater2003.parcels_questing.block.ComputerBlock;
import io.github.xeater2003.parcels_questing.block.ComputerBlockEntity;
import io.github.xeater2003.parcels_questing.computer.Emails;
import io.github.xeater2003.parcels_questing.computer.Shop;
import io.github.xeater2003.parcels_questing.data.DataLoader;
import io.github.xeater2003.parcels_questing.data.ItemSpec;
import io.github.xeater2003.parcels_questing.data.Offer;
import io.github.xeater2003.parcels_questing.data.QuestData;
import io.github.xeater2003.parcels_questing.item.PackageItem;
import io.github.xeater2003.parcels_questing.net.ComputerAction;
import io.github.xeater2003.parcels_questing.net.ComputerState;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import io.github.xeater2003.parcels_questing.progress.ProgressData;
import io.github.xeater2003.parcels_questing.progress.TeamProgress;
import io.github.xeater2003.parcels_questing.progress.TeamProgress.EmailType;
import io.github.xeater2003.parcels_questing.progress.Teams;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.List;
import java.util.UUID;

/** Phase 3: the computer, e-mails, the shop and endgame. */
final class ComputerTest {
    private ComputerTest() {
    }

    private static long count(TeamProgress team, EmailType type) {
        return team.emails.stream().filter(e -> e.type() == type).count();
    }

    private static boolean inInbox(TeamProgress team, net.minecraft.world.item.Item item) {
        return team.inbox.getItems().stream().anyMatch(s -> PackageItem.contents(s).stream().anyMatch(i -> i.is(item)));
    }

    static void run(GameTestHelper helper, ServerPlayer player, Runnable then) {
        var server = player.getServer();
        var level = helper.getLevel();
        var party = Teams.partyOf(player).orElseThrow();
        CommandGameTest.run(player, "parcels quest reset-all", true);
        TeamProgress team = ProgressData.get(server).teams().get(party.getId());

        // An offer of something that exists here, so it can be bought without the pack's mods.
        QuestData real = QuestData.get();
        Offer bread = new Offer(UUID.randomUUID(),
                new ItemSpec(ResourceLocation.withDefaultNamespace("bread"), 3, null), 50, 5, false);
        QuestData.set(new QuestData(real.traders(), real.contracts(), real.endgame(), List.of(bread),
                real.daily(), real.features(), List.of()));

        // Reaching the computer level: one computer, plus "Now available" mails.
        CommandGameTest.run(player, "parcels level set 10", true);
        helper.assertTrue(inInbox(team, ModRegistry.COMPUTER_ITEM.get()), "computer parcel");
        helper.assertTrue(count(team, EmailType.OFFER) == 1, "offer e-mail");
        CommandGameTest.run(player, "parcels tick offer", true);
        helper.assertTrue(count(team, EmailType.CONTRACT) == 1, "contracts come by e-mail now");
        Contracts contracts = Contracts.of(server, party);
        for (int i = 0; i < 6; i++) Emails.offerRandom(contracts, false);
        helper.assertTrue(count(team, EmailType.CONTRACT) == 3, "at most three unaccepted");

        // The computer needs its owner, the level and power.
        BlockPos pos = helper.absolutePos(new BlockPos(0, 1, 0));
        level.setBlockAndUpdate(pos, ModRegistry.COMPUTER.get().defaultBlockState());
        ModRegistry.COMPUTER.get().setPlacedBy(level, pos, level.getBlockState(pos), player, ItemStack.EMPTY);
        var computer = (ComputerBlockEntity) level.getBlockEntity(pos);
        helper.assertTrue(ComputerBlock.use(computer, player) == null, "no power");
        computer.fill();
        helper.assertTrue(ComputerBlock.use(computer, player) != null, "usable");

        var mail = team.emails.stream().filter(e -> e.type() == EmailType.CONTRACT).findFirst().orElseThrow();
        helper.assertTrue(Emails.accept(contracts, mail.id()) && team.active.containsKey(mail.target()), "accepted");
        helper.assertTrue(count(team, EmailType.CONTRACT) == 2, "accepted mail is gone");

        // Shop.
        helper.assertTrue(Shop.buy(contracts, bread.id()).equals("Insufficient Balance"), "too poor");
        CommandGameTest.run(player, "parcels balance set 60", true);
        Shop.buy(contracts, bread.id());
        helper.assertTrue(team.money == 10 && team.deliveries.size() == 1, "paid and ordered");
        team.inbox.clearContent();
        CommandGameTest.run(player, "parcels tick shop", true);
        helper.assertTrue(inInbox(team, net.minecraft.world.item.Items.BREAD), "bread delivered");

        CommandGameTest.run(player, "parcels quest complete-level 2", true);
        // The accepted contract was random and may just have been completed, so make sure one is active.
        CommandGameTest.run(player, "parcels quest give \"A Picture of the Cube\"", true);
        CommandGameTest.run(player, "parcels mail send text Hello there", true);
        CommandGameTest.run(player, "parcels mail send congratulations", true);
        CommandGameTest.run(player, "parcels mail send offer minecraft:bread", true);

        // What the screen receives survives the trip over the network.
        ComputerState state = ComputerState.of(contracts, pos, "");
        helper.assertTrue(!state.mails().isEmpty() && state.offers().size() == 1 && !state.notes().isEmpty()
                && !state.log().isEmpty(), "screen data");
        var buf = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), server.registryAccess(), ConnectionType.NEOFORGE);
        try {
            var field = ComputerState.class.getDeclaredField("CODEC");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            var codec = (net.minecraft.network.codec.StreamCodec<RegistryFriendlyByteBuf, ComputerState>) field.get(null);
            codec.encode(buf, state);
            ComputerState read = codec.decode(buf);
            helper.assertTrue(read.mails().size() == state.mails().size() && read.log().size() == state.log().size()
                    && buf.readableBytes() == 0, "round trip");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }

        // Saving keeps e-mails and orders.
        CommandGameTest.run(player, "parcels balance set 60", true);
        Shop.buy(contracts, bread.id());
        String backup = "computer_" + System.currentTimeMillis();
        int mails = team.emails.size();
        CommandGameTest.run(player, "parcels backup " + backup, true);
        CommandGameTest.run(player, "parcels load " + backup, true);
        TeamProgress loaded = ProgressData.get(server).teams().get(party.getId());
        helper.assertTrue(loaded.emails.size() == mails && loaded.deliveries.size() == 1, "saved");

        // Endgame.
        CommandGameTest.run(player, "parcels mail clear", true);
        CommandGameTest.run(player, "parcels quest complete-all", true);
        helper.assertTrue(loaded.endgame && count(loaded, EmailType.CONGRATS) == 1, "congratulations");
        loaded.active.clear();
        CommandGameTest.run(player, "parcels tick offer", true);
        var endgame = loaded.emails.stream().filter(e -> e.type() == EmailType.CONTRACT).findFirst().orElseThrow();
        helper.assertTrue(real.endgame().containsKey(endgame.target()), "endgame contract");
        helper.assertTrue(!Emails.offerRandom(Contracts.of(server, party), false), "one endgame mail at a time");
        CommandGameTest.run(player, "parcels level set 80", true);
        Emails.accept(Contracts.of(server, party), endgame.id());
        helper.assertTrue(loaded.active.get(endgame.target()).levelReceived == endgame.levelReceived(),
                "amounts fixed when it arrived");

        DataLoader.load(server);
        // Accepting through the computer itself, as a click on the screen does.
        CommandGameTest.run(player, "parcels endgame off", true);
        CommandGameTest.run(player, "parcels mail clear", true);
        loaded.active.clear();
        var owner = Contracts.of(server, party);
        Emails.contract(owner, real.contracts().values().iterator().next());
        computer.fill();
        player.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1.5);
        try {
            var handle = ComputerAction.class.getDeclaredMethod("handle", ServerPlayer.class);
            handle.setAccessible(true);
            handle.invoke(new ComputerAction(pos, ComputerAction.Kind.ACCEPT, loaded.emails.getLast().id()), player);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }

        helper.runAfterDelay(45, () -> {
            for (String name : List.of("level_1", "level_5", "computer_age", "computer_accept")) {
                var advancement = server.getAdvancements()
                        .get(ResourceLocation.fromNamespaceAndPath("parcels_questing", name));
                helper.assertTrue(advancement != null
                        && player.getAdvancements().getOrStartProgress(advancement).isDone(), "advancement " + name);
            }
            helper.assertTrue(computer.energy().getEnergyStored() < ComputerBlockEntity.CAPACITY
                    && level.getBlockState(pos).getValue(ComputerBlock.ON), "drains and shows it is on");
            then.run();
        });
    }
}
