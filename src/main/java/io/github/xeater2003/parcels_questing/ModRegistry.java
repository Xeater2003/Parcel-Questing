package io.github.xeater2003.parcels_questing;

import io.github.xeater2003.parcels_questing.data.VoiceInfo;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.xeater2003.parcels_questing.block.BulletinBoardBlock;
import io.github.xeater2003.parcels_questing.block.ComputerBlock;
import io.github.xeater2003.parcels_questing.block.ComputerBlockEntity;
import io.github.xeater2003.parcels_questing.block.MailboxBlock;
import io.github.xeater2003.parcels_questing.block.MailboxPostBlock;
import io.github.xeater2003.parcels_questing.block.TeamBlockEntity;
import io.github.xeater2003.parcels_questing.item.ContractItem;
import io.github.xeater2003.parcels_questing.item.LetterItem;
import io.github.xeater2003.parcels_questing.item.PackageItem;
import io.github.xeater2003.parcels_questing.logistics.Logistics;
import io.github.xeater2003.parcels_questing.menu.MailboxMenu;
import io.github.xeater2003.parcels_questing.menu.PackageMenu;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.UUID;

public final class ModRegistry {
    private static final String ID = ParcelsQuesting.MOD_ID;
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    /** The contract on a contract item. Name and trader are carried so tooltips work on any client. */
    public record ContractRef(UUID id, String name, String trader) {
        static final Codec<ContractRef> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(ContractRef::id),
                Codec.STRING.fieldOf("name").forGetter(ContractRef::name),
                Codec.STRING.fieldOf("trader").forGetter(ContractRef::trader)).apply(i, ContractRef::new));
        static final StreamCodec<io.netty.buffer.ByteBuf, ContractRef> STREAM = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, ContractRef::id, ByteBufCodecs.STRING_UTF8, ContractRef::name,
                ByteBufCodecs.STRING_UTF8, ContractRef::trader, ContractRef::new);
    }

    public record LetterData(String trader, String skin, boolean hideBody, String title, String text,
                             VoiceInfo voice) {
        static final Codec<LetterData> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("trader").forGetter(LetterData::trader),
                Codec.STRING.fieldOf("skin").forGetter(LetterData::skin),
                Codec.BOOL.fieldOf("hideBody").forGetter(LetterData::hideBody),
                Codec.STRING.fieldOf("title").forGetter(LetterData::title),
                Codec.STRING.fieldOf("text").forGetter(LetterData::text),
                VoiceInfo.CODEC.optionalFieldOf("voice", VoiceInfo.NONE).forGetter(LetterData::voice))
                .apply(i, LetterData::new));
        static final StreamCodec<io.netty.buffer.ByteBuf, LetterData> STREAM = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, LetterData::trader, ByteBufCodecs.STRING_UTF8, LetterData::skin,
                ByteBufCodecs.BOOL, LetterData::hideBody, ByteBufCodecs.STRING_UTF8, LetterData::title,
                ByteBufCodecs.STRING_UTF8, LetterData::text, VoiceInfo.STREAM, LetterData::voice, LetterData::new);
    }

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ContractRef>> CONTRACT_REF =
            COMPONENTS.registerComponentType("contract", b -> b.persistent(ContractRef.CODEC).networkSynchronized(ContractRef.STREAM));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LetterData>> LETTER_DATA =
            COMPONENTS.registerComponentType("letter", b -> b.persistent(LetterData.CODEC).networkSynchronized(LetterData.STREAM));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> SENDER =
            COMPONENTS.registerComponentType("sender", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));

    private static BlockBehaviour.Properties wood() {
        return BlockBehaviour.Properties.of().strength(2.0f).sound(SoundType.WOOD).noOcclusion();
    }

    public static final DeferredBlock<MailboxBlock> MAILBOX = BLOCKS.register("mailbox", () -> new MailboxBlock(wood()));
    public static final DeferredBlock<MailboxPostBlock> MAILBOX_POST = BLOCKS.register("mailbox_post", () -> new MailboxPostBlock(wood()));
    public static final DeferredBlock<BulletinBoardBlock> BULLETIN_BOARD = BLOCKS.register("bulletin_board", () -> new BulletinBoardBlock(wood()));

    public static final DeferredItem<BlockItem> MAILBOX_ITEM = ITEMS.registerSimpleBlockItem(MAILBOX);
    public static final DeferredItem<BlockItem> MAILBOX_POST_ITEM = ITEMS.registerSimpleBlockItem(MAILBOX_POST);
    public static final DeferredItem<BlockItem> BULLETIN_BOARD_ITEM = ITEMS.registerSimpleBlockItem(BULLETIN_BOARD);

    public static final DeferredBlock<ComputerBlock> COMPUTER = BLOCKS.register("computer",
            () -> new ComputerBlock(wood().sound(SoundType.METAL)));
    public static final DeferredItem<BlockItem> COMPUTER_ITEM = ITEMS.registerSimpleBlockItem(COMPUTER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ComputerBlockEntity>> COMPUTER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("computer", () -> BlockEntityType.Builder
                    .of(ComputerBlockEntity::new, COMPUTER.get()).build(null));

    public static final DeferredItem<PackageItem> ENVELOPE = ITEMS.register("envelope",
            () -> new PackageItem(new Item.Properties().stacksTo(16), 1, false));
    public static final DeferredItem<PackageItem> PARCEL = ITEMS.register("parcel",
            () -> new PackageItem(new Item.Properties().stacksTo(16), 5, false));
    public static final DeferredItem<PackageItem> SEALED_ENVELOPE = ITEMS.register("sealed_envelope",
            () -> new PackageItem(new Item.Properties().stacksTo(1), 1, true));
    public static final DeferredItem<PackageItem> SEALED_PARCEL = ITEMS.register("sealed_parcel",
            () -> new PackageItem(new Item.Properties().stacksTo(1), 5, true));
    public static final DeferredItem<ContractItem> CONTRACT = ITEMS.register("contract",
            () -> new ContractItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<LetterItem> LETTER = ITEMS.register("letter",
            () -> new LetterItem(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TeamBlockEntity>> TEAM_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("team_block", () -> BlockEntityType.Builder
                    .of(TeamBlockEntity::new, MAILBOX.get(), BULLETIN_BOARD.get()).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<MailboxMenu>> MAILBOX_MENU =
            MENUS.register("mailbox", () -> IMenuTypeExtension.create((id, inv, buf) -> new MailboxMenu(id, inv)));
    public static final DeferredHolder<MenuType<?>, MenuType<PackageMenu>> PACKAGE_MENU =
            MENUS.register("package", () -> IMenuTypeExtension.create(PackageMenu::new));

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.literal("Parcels & Co."))
                .icon(() -> MAILBOX_ITEM.get().getDefaultInstance())
                .displayItems((params, out) -> java.util.stream.Stream.concat(ITEMS.getEntries().stream(),
                                Logistics.ITEMS.getEntries().stream())
                        // Contracts and letters are empty without their data, so they aren't listed.
                        .filter(e -> e != CONTRACT && e != LETTER && e != Logistics.DRONE_MODEL
                                && e != Logistics.VAN_MODEL && e != Logistics.ROCKET_MODEL)
                        .forEach(e -> out.accept(e.get())))
                .build());
    }

    private ModRegistry() {
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        COMPONENTS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        TABS.register(bus);
    }
}
