package io.github.xeater2003.parcels_questing.net;

import io.github.xeater2003.parcels_questing.data.VoiceInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Everything the contract screen shows, prepared by the server. */
public record ContractView(Component title, String trader, String profession, String skin, boolean hideBody,
                           String description, String note, String friendship, List<Component> wants, List<ItemStack> rewards, long xp, long money, VoiceInfo voice,
                           List<List<ItemStack>> icons) {
    static final StreamCodec<RegistryFriendlyByteBuf, ContractView> CODEC = StreamCodec.of((buf, v) -> {
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, v.title);
        buf.writeUtf(v.trader);
        buf.writeUtf(v.profession);
        buf.writeUtf(v.skin);
        buf.writeBoolean(v.hideBody);
        buf.writeUtf(v.description);
        buf.writeUtf(v.note);
        buf.writeUtf(v.friendship);
        ComponentSerialization.TRUSTED_STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, v.wants);
        ItemStack.OPTIONAL_LIST_STREAM_CODEC.encode(buf, v.rewards);
        buf.writeVarLong(v.xp);
        buf.writeVarLong(v.money);
        VoiceInfo.STREAM.encode(buf, v.voice);
        ItemStack.OPTIONAL_LIST_STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, v.icons);
    }, buf -> new ContractView(ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf), buf.readUtf(), buf.readUtf(),
            buf.readUtf(), buf.readBoolean(), buf.readUtf(), buf.readUtf(), buf.readUtf(),
            ComponentSerialization.TRUSTED_STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf),
            ItemStack.OPTIONAL_LIST_STREAM_CODEC.decode(buf), buf.readVarLong(), buf.readVarLong(),
            VoiceInfo.STREAM.decode(buf), ItemStack.OPTIONAL_LIST_STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf)));
}
