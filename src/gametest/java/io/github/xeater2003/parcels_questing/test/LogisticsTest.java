package io.github.xeater2003.parcels_questing.test;

import io.github.xeater2003.parcels_questing.item.PackageItem;
import io.github.xeater2003.parcels_questing.logistics.BarrelBlockEntity;
import io.github.xeater2003.parcels_questing.logistics.BoxBlockEntity;
import io.github.xeater2003.parcels_questing.logistics.Drone;
import io.github.xeater2003.parcels_questing.logistics.Logistics;
import io.github.xeater2003.parcels_questing.logistics.MachineBlockEntity;
import io.github.xeater2003.parcels_questing.mail.Shipping;
import io.github.xeater2003.parcels_questing.data.QuestData;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import io.github.xeater2003.parcels_questing.progress.ProgressData;
import io.github.xeater2003.parcels_questing.progress.TeamProgress;
import io.github.xeater2003.parcels_questing.progress.Teams;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

import java.util.List;
import java.util.UUID;

/** Phase 4: boxes, barrels, machines, liquid energy and the drone. */
final class LogisticsTest {
    private LogisticsTest() {
    }

    private static ItemStack of(int tier, boolean barrel) {
        return new ItemStack((barrel ? Logistics.BARREL_ITEMS : Logistics.BOX_ITEMS).get(tier - 1).get());
    }

    private static int count(ItemStack box) {
        return PackageItem.contents(box).stream().mapToInt(ItemStack::getCount).sum();
    }

    private static int mb(ItemStack barrel) {
        return barrel.getOrDefault(Logistics.FLUID_CONTENT.get(), SimpleFluidContent.EMPTY).getAmount();
    }

    private static MachineBlockEntity machine(GameTestHelper helper, ServerPlayer player, BlockPos pos, Block block) {
        var level = helper.getLevel();
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        block.setPlacedBy(level, pos, level.getBlockState(pos), player, ItemStack.EMPTY);
        return (MachineBlockEntity) level.getBlockEntity(pos);
    }

    static void run(GameTestHelper helper, ServerPlayer player, Runnable then) {
        var server = player.getServer();
        var level = helper.getLevel();
        var party = Teams.partyOf(player).orElseThrow();
        CommandGameTest.run(player, "parcels quest reset-all", true);
        TeamProgress team = ProgressData.get(server).teams().get(party.getId());
        BlockPos base = helper.absolutePos(new BlockPos(0, 1, 0));

        // Entities (the drone, the pig) only move in active chunks, and the test can land across a chunk border.
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) level.setChunkForced((base.getX() >> 4) + x, (base.getZ() >> 4) + z, true);
        }

        // A placed box keeps its contents when broken.
        player.setItemInHand(InteractionHand.MAIN_HAND, of(2, false));
        CommandGameTest.run(player, "parcels box fill minecraft:dirt 100", true);
        ItemStack box = player.getMainHandItem().copy();
        helper.assertTrue(count(box) == 100, "box filled");
        BlockPos boxPos = base.east(2);
        level.setBlockAndUpdate(boxPos, Logistics.BOXES.get(1).get().defaultBlockState());
        var placed = (BoxBlockEntity) level.getBlockEntity(boxPos);
        placed.applyComponentsFromItemStack(box);
        helper.assertTrue(placed.items.getStackInSlot(0).getCount() == 64, "contents placed");
        var drops = Block.getDrops(level.getBlockState(boxPos), level, boxPos, placed);
        helper.assertTrue(drops.size() == 1 && count(drops.getFirst()) == 100, "box keeps contents");

        player.setItemInHand(InteractionHand.MAIN_HAND, of(1, true));
        CommandGameTest.run(player, "parcels barrel fill minecraft:water 5000", true);
        ItemStack barrel = player.getMainHandItem().copy();
        helper.assertTrue(mb(barrel) == 1000, "tier 1 barrel holds a bucket");
        level.setBlockAndUpdate(boxPos, Logistics.BARRELS.getFirst().get().defaultBlockState());
        var placedBarrel = (BarrelBlockEntity) level.getBlockEntity(boxPos);
        placedBarrel.applyComponentsFromItemStack(barrel);
        drops = Block.getDrops(level.getBlockState(boxPos), level, boxPos, placedBarrel);
        helper.assertTrue(drops.size() == 1 && mb(drops.getFirst()) == 1000, "barrel keeps fluid");
        level.setBlockAndUpdate(boxPos, Blocks.AIR.defaultBlockState());

        // Fluids are handed in from barrels.
        var energyJob = QuestData.get().job(UUID.fromString("edb577e0-608e-11eb-ae95-000000000002"));
        var contracts = Contracts.of(server, party);
        contracts.give(energyJob);
        ItemStack energyBarrel = of(2, true);
        energyBarrel.set(Logistics.FLUID_CONTENT.get(),
                SimpleFluidContent.copyOf(new FluidStack(Logistics.ENERGY.get(), 4000)));
        Shipping.ship(contracts, energyBarrel);
        helper.assertTrue(energyBarrel.isEmpty() && team.active.get(energyJob.id()).progress(energyJob)[0] == 4000,
                "barrel handed in");
        contracts.reset(energyJob);

        var packager = machine(helper, player, base.east(4), Logistics.PACKAGER.get());
        packager.items.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 10));
        packager.items.setStackInSlot(1, of(3, false));
        packager.items.setStackInSlot(2, new ItemStack(Logistics.UPGRADES.get(2).get()));
        packager.energy.receiveEnergy(MachineBlockEntity.CAPACITY, false);
        var fluidPackager = machine(helper, player, base.east(6), Logistics.PACKAGER.get());
        fluidPackager.tank.fill(new FluidStack(Logistics.ENERGY.get(), 500), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        fluidPackager.items.setStackInSlot(1, of(1, true));
        fluidPackager.energy.receiveEnergy(MachineBlockEntity.CAPACITY, false);

        var liquifier = machine(helper, player, base.east(8), Logistics.LIQUIFIER.get());
        liquifier.energy.receiveEnergy(1000, false);
        liquifier.items.setStackInSlot(1, new ItemStack(Items.BUCKET));

        // Liquid energy hurts.
        BlockPos pool = base.south(4);
        level.setBlockAndUpdate(pool.below(), Blocks.STONE.defaultBlockState());
        for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            level.setBlockAndUpdate(pool.relative(side), Blocks.STONE.defaultBlockState());
        }
        level.setBlockAndUpdate(pool, Logistics.ENERGY_BLOCK.get().defaultBlockState());
        // A lid, so it can't hop out of the pool.
        level.setBlockAndUpdate(pool.above(), Blocks.GLASS.defaultBlockState());
        var pig = EntityType.PIG.create(level);
        pig.setPos(pool.getX() + 0.5, pool.getY(), pool.getZ() + 0.5);
        level.addFreshEntity(pig);

        // The drone pad.
        CommandGameTest.run(player, "parcels quest give \"A Dirt Snack\"", true);
        var pad = machine(helper, player, base.above(3), Logistics.DRONE_PAD.get());
        ItemStack cargo = of(1, false);
        PackageItem.setContents(cargo, List.of(new ItemStack(Items.DIRT, 5)));
        helper.assertTrue(pad.items.insertItem(0, new ItemStack(Items.DIRT, 5), true).getCount() == 4, "one item only");
        var menu = new io.github.xeater2003.parcels_questing.logistics.MachineMenu(9, player.getInventory(),
                pad.kind.ordinal(), pad.items.getSlots(), pad);
        helper.assertTrue(menu.getSlot(0).getMaxStackSize(new ItemStack(Items.DIRT, 64)) == 1, "screen slot holds one");
        pad.items.setStackInSlot(0, cargo);
        pad.energy.receiveEnergy(MachineBlockEntity.CAPACITY, false);

        helper.runAfterDelay(100, () -> {
            helper.assertTrue(count(packager.items.getStackInSlot(1)) == 10 && packager.items.getStackInSlot(0).isEmpty()
                    && packager.energy.getEnergyStored() < MachineBlockEntity.CAPACITY, "items packed");
            helper.assertTrue(mb(fluidPackager.items.getStackInSlot(1)) == 500, "fluid packed");
            helper.assertTrue(liquifier.items.getStackInSlot(1).is(Logistics.ENERGY_BUCKET.get()), "bucket of energy");
            liquifier.reverse = true;
            // Called directly: the test server ticks faster than the area loads, so the pig may not have ticked.
            level.getBlockState(pool).entityInside(level, pool, pig);
            helper.assertTrue(pig.getHealth() < pig.getMaxHealth() || !pig.isAlive(), "electrocuted");
            pig.discard();
            level.setBlockAndUpdate(pool, Blocks.AIR.defaultBlockState());

            var drone = (Drone) level.getEntity(pad.drone);
            helper.assertTrue(drone != null && drone.state() == Drone.State.UP && pad.items.getStackInSlot(0).isEmpty(),
                    "drone took off");
            helper.assertTrue(drone.speed() == 0.1, "speed");
            CommandGameTest.run(player, "parcels drone finish", true);
            helper.assertTrue(team.completed.keySet().stream().anyMatch(id -> QuestData.get().job(id).title().equals("A Dirt Snack")),
                    "delivered by drone");
            helper.runAfterDelay(150, () -> {
                helper.assertTrue(drone.landed() && count(pad.items.getStackInSlot(2)) == 4, "leftovers came back: " + drone.state() + " y=" + (drone.getY() - pad.getBlockPos().getY()) + " removed=" + drone.isRemoved() + " slot=" + pad.items.getStackInSlot(2) + " cargo=" + drone.cargo());
                helper.assertTrue(liquifier.tank.getFluidAmount() == 0 && liquifier.energy.getEnergyStored() == 0
                        || liquifier.energy.getEnergyStored() > 0, "liquid back to power");
                level.setBlockAndUpdate(pad.getBlockPos(), Blocks.AIR.defaultBlockState());
                helper.runAfterDelay(5, () -> {
                    helper.assertTrue(drone.isRemoved(), "drone explodes without its pad");
                    then.run();
                });
            });
        });
    }
}
