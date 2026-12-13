package io.github.xeater2003.parcels_questing.net;

import io.github.xeater2003.parcels_questing.ModSounds;
import io.github.xeater2003.parcels_questing.ModTriggers;
import io.github.xeater2003.parcels_questing.ParcelsQuesting;
import io.github.xeater2003.parcels_questing.block.ComputerBlock;
import io.github.xeater2003.parcels_questing.block.ComputerBlockEntity;
import io.github.xeater2003.parcels_questing.computer.Emails;
import io.github.xeater2003.parcels_questing.computer.Shop;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

import java.util.UUID;

/** Something clicked on the computer screen. The server checks everything again. */
public record ComputerAction(BlockPos pos, Kind kind, UUID id) implements CustomPacketPayload {
    public enum Kind { ACCEPT, BUY, READ }

    public static final Type<ComputerAction> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ParcelsQuesting.MOD_ID, "computer_action"));

    static final StreamCodec<RegistryFriendlyByteBuf, ComputerAction> CODEC = StreamCodec.of((buf, a) -> {
        buf.writeBlockPos(a.pos);
        buf.writeEnum(a.kind);
        buf.writeUUID(a.id);
    }, buf -> new ComputerAction(buf.readBlockPos(), buf.readEnum(Kind.class), buf.readUUID()));

    @Override
    public Type<ComputerAction> type() {
        return TYPE;
    }

    void handle(ServerPlayer player) {
        var level = player.serverLevel();
        if (!level.isLoaded(pos) || player.distanceToSqr(pos.getCenter()) > 64
                || !(level.getBlockEntity(pos) instanceof ComputerBlockEntity computer)) return;
        Contracts team = ComputerBlock.use(computer, player);
        if (team == null) return;
        String message = "";
        switch (kind) {
            case ACCEPT -> {
                boolean accepted = Emails.accept(team, id);
                if (accepted) ModTriggers.COMPUTER_ACCEPT.get().fire(player, team.progress.level());
                message = accepted ? "Contract accepted" : "You already accepted this contract";
            }
            case BUY -> {
                long before = team.progress.money;
                message = Shop.buy(team, id);
                if (team.progress.money < before) {
                    level.playSound(null, pos, ModSounds.CASH_REGISTER.get(), SoundSource.BLOCKS, 1f, 1f);
                }
            }
            case READ -> Emails.markRead(team.progress, id);
        }
        ComputerState.send(player, team, pos, message);
    }
}
