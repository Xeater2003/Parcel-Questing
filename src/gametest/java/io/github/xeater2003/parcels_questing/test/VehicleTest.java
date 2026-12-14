package io.github.xeater2003.parcels_questing.test;

import io.github.xeater2003.parcels_questing.data.QuestData;
import io.github.xeater2003.parcels_questing.item.PackageItem;
import io.github.xeater2003.parcels_questing.logistics.Drone;
import io.github.xeater2003.parcels_questing.logistics.Logistics;
import io.github.xeater2003.parcels_questing.logistics.MachineBlock;
import io.github.xeater2003.parcels_questing.logistics.MachineBlockEntity;
import io.github.xeater2003.parcels_questing.logistics.MachineMenu;
import io.github.xeater2003.parcels_questing.logistics.Road;
import io.github.xeater2003.parcels_questing.progress.ProgressData;
import io.github.xeater2003.parcels_questing.progress.TeamProgress;
import io.github.xeater2003.parcels_questing.progress.Teams;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;

import java.util.List;

/** The delivery van and the cargo rocket. */
final class VehicleTest {
    private VehicleTest() {
    }

    private static MachineBlockEntity station(GameTestHelper helper, ServerPlayer player, BlockPos pos, Block block) {
        var state = block.defaultBlockState().setValue(MachineBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(pos, state);
        block.setPlacedBy(helper.getLevel(), pos, state, player, ItemStack.EMPTY);
        return (MachineBlockEntity) helper.getLevel().getBlockEntity(pos);
    }

    static void run(GameTestHelper helper, ServerPlayer player, Runnable then) {
        var level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(0, 8, 0));
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) level.setChunkForced((base.getX() >> 4) + x, (base.getZ() >> 4) + z, true);
        }
        // A road with a bend: ten blocks south, then east.
        for (int z = 1; z <= 10; z++) level.setBlockAndUpdate(base.offset(0, -1, z), Blocks.DIRT_PATH.defaultBlockState());
        for (int x = 1; x <= 4; x++) level.setBlockAndUpdate(base.offset(x, -1, 10), Blocks.GRAVEL.defaultBlockState());
        helper.assertTrue(Road.from(level, base, Direction.SOUTH).size() == 14, "road followed round the bend");
        helper.assertTrue(Road.from(level, base, Direction.NORTH).isEmpty(), "no road behind");

        var party = Teams.partyOf(player).orElseThrow();
        CommandGameTest.run(player, "parcels quest reset-all", true);
        CommandGameTest.run(player, "parcels quest give \"A Dirt Snack\"", true);
        TeamProgress team = ProgressData.get(player.getServer()).teams().get(party.getId());

        var garage = station(helper, player, base, Logistics.VAN_GARAGE.get());
        var pad = station(helper, player, base.offset(8, 0, 0), Logistics.LAUNCH_PAD.get());
        var menu = new MachineMenu(9, player.getInventory(), pad.kind.ordinal(), pad.items.getSlots(), pad);
        helper.assertTrue(menu.slots.size() == 19 + 36, "rocket screen slots");
        // Each covers 3 x 3, and pipes work from any block of it.
        BlockPos corner = base.offset(1, 2, -2);
        helper.assertTrue(level.getBlockState(corner).is(Logistics.GARAGE_PART.get()), "garage built");
        BlockPos padCorner = pad.getBlockPos().offset(1, 0, -2);
        helper.assertTrue(level.getBlockState(padCorner).is(Logistics.PAD_PART.get()), "pad built");
        helper.assertTrue(level.getCapability(Capabilities.EnergyStorage.BLOCK, padCorner, Direction.UP) == pad.energy,
                "power through a part");
        ItemStack dirt = new ItemStack(Logistics.BOXES.getFirst().get());
        PackageItem.setContents(dirt, List.of(new ItemStack(Items.DIRT, 3)));
        garage.items.setStackInSlot(0, new ItemStack(Items.STICK));
        garage.items.setStackInSlot(3, dirt);
        garage.energy.receiveEnergy(MachineBlockEntity.CAPACITY, false);
        for (int slot = 0; slot < pad.items.getSlots(); slot++) {
            if (pad.kind.isCargo(slot)) pad.items.setStackInSlot(slot, new ItemStack(Items.STICK));
        }
        pad.energy.receiveEnergy(MachineBlockEntity.CAPACITY, false);

        // Past the five seconds a half empty van waits.
        helper.runAfterDelay(130, () -> {
            var van = (Drone) level.getEntity(garage.drone);
            var rocket = (Drone) level.getEntity(pad.drone);
            helper.assertTrue(van != null && !van.landed() && van.load().size() == 2, "van left with both");
            helper.assertTrue(rocket != null && !rocket.landed() && rocket.load().size() == 9, "full rocket left");
            CommandGameTest.run(player, "parcels drone finish", true);
            helper.runAfterDelay(200, () -> {
                helper.assertTrue(team.completed.keySet().stream()
                        .anyMatch(id -> QuestData.get().job(id).title().equals("A Dirt Snack")), "delivered by van");
                helper.assertTrue(van.landed() && van.position().distanceTo(garage.getBlockPos().north().getBottomCenter()) < 0.3,
                        "van back home: " + van.state() + " " + van.position());
                helper.assertTrue(rocket.landed(), "rocket back: " + rocket.state() + " " + rocket.getY());
                int back = 0;
                for (int slot = 0; slot < pad.items.getSlots(); slot++) {
                    if (pad.kind.isReturned(slot) && !pad.items.getStackInSlot(slot).isEmpty()) back++;
                }
                helper.assertTrue(back == 9, "unwanted cargo came back: " + back);
                level.setBlockAndUpdate(garage.getBlockPos(), Blocks.AIR.defaultBlockState());
                helper.assertTrue(level.getBlockState(corner).isAir(), "garage taken down with it");
                level.setBlockAndUpdate(padCorner, Blocks.AIR.defaultBlockState());
                helper.assertTrue(level.getBlockState(pad.getBlockPos()).isAir(), "breaking a part breaks the pad");
                helper.runAfterDelay(5, then);
            });
        });
    }
}
