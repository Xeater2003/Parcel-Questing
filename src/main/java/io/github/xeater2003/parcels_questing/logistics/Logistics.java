package io.github.xeater2003.parcels_questing.logistics;

import io.github.xeater2003.parcels_questing.ModSounds;
import io.github.xeater2003.parcels_questing.ParcelsQuesting;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.core.BlockPos;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.inventory.MenuType;

import java.util.ArrayList;
import java.util.List;

/** Everything registered for phase 4: boxes, barrels, machines, upgrades, liquid energy and the drone. */
public final class Logistics {
    private static final String ID = ParcelsQuesting.MOD_ID;
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    private static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, ID);
    private static final DeferredRegister<net.minecraft.world.level.material.Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, ID);

    public static final int TIERS = 6;
    public static final int[] BOX_STACKS = {1, 4, 9, 18, 27, 54};
    public static final int[] BARREL_MB = {1000, 4000, 16000, 64000, 256000, 1024000};
    public static final ResourceKey<DamageType> ELECTROCUTION = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(ID, "electrocution"));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SimpleFluidContent>> FLUID_CONTENT =
            COMPONENTS.registerComponentType("fluid", b -> b.persistent(SimpleFluidContent.CODEC)
                    .networkSynchronized(SimpleFluidContent.STREAM_CODEC));

    private static BlockBehaviour.Properties props(SoundType sound) {
        return BlockBehaviour.Properties.of().strength(1.5f).sound(sound).noOcclusion();
    }

    public static final List<DeferredBlock<BoxBlock>> BOXES = new ArrayList<>();
    public static final List<DeferredBlock<BarrelBlock>> BARRELS = new ArrayList<>();
    public static final List<DeferredItem<Item>> BOX_ITEMS = new ArrayList<>();
    public static final List<DeferredItem<Item>> BARREL_ITEMS = new ArrayList<>();
    public static final List<DeferredItem<UpgradeItem>> UPGRADES = new ArrayList<>();

    static {
        for (int tier = 1; tier <= TIERS; tier++) {
            int t = tier;
            var box = BLOCKS.register("cardboard_box_tier_" + t, () -> new BoxBlock(props(SoundType.WOOL), t));
            var barrel = BLOCKS.register("barrel_tier_" + t, () -> new BarrelBlock(props(SoundType.WOOD), t));
            BOXES.add(box);
            BARRELS.add(barrel);
            BOX_ITEMS.add(ITEMS.register("cardboard_box_tier_" + t,
                    () -> new StorageItem(box.get(), new Item.Properties().stacksTo(1), t)));
            BARREL_ITEMS.add(ITEMS.register("barrel_tier_" + t,
                    () -> new StorageItem(barrel.get(), new Item.Properties().stacksTo(1), t)));
        }
    }

    public static final DeferredItem<Item> UPGRADE_BASE = ITEMS.registerSimpleItem("upgrade_base");

    static {
        for (int tier = 1; tier <= TIERS; tier++) {
            int t = tier;
            UPGRADES.add(ITEMS.register("upgrade_tier_" + t, () -> new UpgradeItem(new Item.Properties().stacksTo(16), t)));
        }
    }

    public static final DeferredBlock<MachineBlock> PACKAGER = BLOCKS.register("packager",
            () -> new MachineBlock(props(SoundType.METAL), MachineKind.PACKAGER));
    public static final DeferredBlock<MachineBlock> LIQUIFIER = BLOCKS.register("energy_liquifier",
            () -> new MachineBlock(props(SoundType.METAL), MachineKind.LIQUIFIER));
    public static final DeferredBlock<MachineBlock> DRONE_PAD = BLOCKS.register("drone_pad",
            () -> new MachineBlock(props(SoundType.METAL), MachineKind.DRONE_PAD));
    public static final DeferredBlock<MachineBlock> VAN_GARAGE = BLOCKS.register("van_garage",
            () -> new MachineBlock(props(SoundType.METAL).pushReaction(PushReaction.BLOCK), MachineKind.VAN_GARAGE));
    public static final DeferredBlock<MachineBlock> LAUNCH_PAD = BLOCKS.register("launch_pad",
            () -> new MachineBlock(props(SoundType.METAL).pushReaction(PushReaction.BLOCK), MachineKind.LAUNCH_PAD));
    public static final DeferredBlock<StationPart> GARAGE_PART = BLOCKS.register("van_garage_part",
            () -> new StationPart(props(SoundType.METAL).pushReaction(PushReaction.BLOCK), MachineKind.VAN_GARAGE));
    public static final DeferredBlock<StationPart> PAD_PART = BLOCKS.register("launch_pad_part",
            () -> new StationPart(props(SoundType.METAL).pushReaction(PushReaction.BLOCK), MachineKind.LAUNCH_PAD));
    /** No recipes: quests (or the shop) hand these out, and the garage and launch pad need them. */
    public static final DeferredItem<Item> VAN_KEYS = ITEMS.registerSimpleItem("van_keys");
    public static final DeferredItem<Item> ROCKET_ENGINE = ITEMS.registerSimpleItem("rocket_engine");
    static {
        ITEMS.registerSimpleBlockItem(VAN_GARAGE);
        ITEMS.registerSimpleBlockItem(LAUNCH_PAD);
        ITEMS.registerSimpleBlockItem(PACKAGER);
        ITEMS.registerSimpleBlockItem(LIQUIFIER);
        ITEMS.registerSimpleBlockItem(DRONE_PAD);
    }

    public static final DeferredHolder<FluidType, FluidType> ENERGY_TYPE = FLUID_TYPES.register("liquid_energy",
            () -> new FluidType(FluidType.Properties.create().descriptionId("fluid." + ID + ".liquid_energy")
                    .lightLevel(10).density(1200).viscosity(1500)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, FlowingFluid> ENERGY =
            FLUIDS.register("liquid_energy", () -> new BaseFlowingFluid.Source(Logistics.FLUID));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, FlowingFluid> ENERGY_FLOWING =
            FLUIDS.register("flowing_liquid_energy", () -> new BaseFlowingFluid.Flowing(Logistics.FLUID));
    public static final DeferredBlock<LiquidBlock> ENERGY_BLOCK = BLOCKS.register("liquid_energy",
            () -> new LiquidBlock(ENERGY.get(), BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).replaceable()
                    .noCollission().strength(100).lightLevel(s -> 10).pushReaction(PushReaction.DESTROY).noLootTable().liquid()) {
                @Override
                protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
                    electrocute(level, entity);
                }
            });
    public static final DeferredItem<BucketItem> ENERGY_BUCKET = ITEMS.register("liquid_energy_bucket",
            () -> new BucketItem(ENERGY.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
    private static final BaseFlowingFluid.Properties FLUID =
            new BaseFlowingFluid.Properties(ENERGY_TYPE, ENERGY, ENERGY_FLOWING).block(ENERGY_BLOCK).bucket(ENERGY_BUCKET);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BoxBlockEntity>> BOX_ENTITY =
            BLOCK_ENTITIES.register("box", () -> BlockEntityType.Builder.of(BoxBlockEntity::new,
                    BOXES.stream().map(DeferredHolder::get).toArray(BoxBlock[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BarrelBlockEntity>> BARREL_ENTITY =
            BLOCK_ENTITIES.register("barrel", () -> BlockEntityType.Builder.of(BarrelBlockEntity::new,
                    BARRELS.stream().map(DeferredHolder::get).toArray(BarrelBlock[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MachineBlockEntity>> MACHINE_ENTITY =
            BLOCK_ENTITIES.register("machine", () -> BlockEntityType.Builder.of(MachineBlockEntity::new,
                    PACKAGER.get(), LIQUIFIER.get(), DRONE_PAD.get(),
                    VAN_GARAGE.get(), LAUNCH_PAD.get()).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<MachineMenu>> MACHINE_MENU =
            MENUS.register("machine", () -> IMenuTypeExtension.create(MachineMenu::new));

    public static final DeferredHolder<EntityType<?>, EntityType<Drone>> DRONE = ENTITIES.register("drone",
            () -> EntityType.Builder.<Drone>of(Drone::new, MobCategory.MISC).sized(0.8f, 0.35f).clientTrackingRange(10)
                    .updateInterval(1).build("drone"));
    public static final DeferredHolder<EntityType<?>, EntityType<Van>> VAN = ENTITIES.register("van",
            () -> EntityType.Builder.<Van>of(Van::new, MobCategory.MISC).sized(2.0f, 1.9f).clientTrackingRange(10)
                    .updateInterval(1).build("van"));
    public static final DeferredHolder<EntityType<?>, EntityType<Rocket>> ROCKET = ENTITIES.register("rocket",
            () -> EntityType.Builder.<Rocket>of(Rocket::new, MobCategory.MISC).sized(2.0f, 5.0f).clientTrackingRange(12)
                    .updateInterval(1).build("rocket"));
    /** Only used to draw the van and the rocket. */
    public static final DeferredItem<Item> VAN_MODEL = ITEMS.registerSimpleItem("van");
    public static final DeferredItem<Item> ROCKET_MODEL = ITEMS.registerSimpleItem("rocket");
    /** Only used to draw the drone. */
    public static final DeferredItem<Item> DRONE_MODEL = ITEMS.registerSimpleItem("drone");

    private Logistics() {
    }

    public static void register(IEventBus bus) {
        COMPONENTS.register(bus);
        FLUID_TYPES.register(bus);
        FLUIDS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        ENTITIES.register(bus);
        bus.addListener(Logistics::capabilities);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BOX_ENTITY.get(), (box, side) -> box.items);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, BARREL_ENTITY.get(), (barrel, side) -> barrel.tank);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, MACHINE_ENTITY.get(), (m, side) -> m.automation());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, MACHINE_ENTITY.get(), (m, side) -> m.energy);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, MACHINE_ENTITY.get(),
                (m, side) -> m.kind.station() ? null : m.tank);
        // Hoppers, pipes and cables work on any block of a big station.
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, entity, side) ->
                level.getBlockEntity(StationPart.station(pos, state)) instanceof MachineBlockEntity m ? m.automation() : null,
                GARAGE_PART.get(), PAD_PART.get());
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, entity, side) ->
                level.getBlockEntity(StationPart.station(pos, state)) instanceof MachineBlockEntity m ? m.energy : null,
                GARAGE_PART.get(), PAD_PART.get());
        for (int i = 0; i < TIERS; i++) {
            int capacity = BARREL_MB[i];
            event.registerItem(Capabilities.FluidHandler.ITEM,
                    (stack, context) -> new FluidHandlerItemStack(FLUID_CONTENT, stack, capacity), BARREL_ITEMS.get(i).get());
        }
    }

    public static void electrocute(Level level, Entity entity) {
        if (!level.isClientSide && entity instanceof LivingEntity && entity.tickCount % 10 == 0
                && entity.hurt(level.damageSources().source(ELECTROCUTION), 3)) {
            level.playSound(null, entity.blockPosition(), ModSounds.ELECTROCUTE.get(), SoundSource.BLOCKS, 0.4f, 1f);
        }
    }
}
