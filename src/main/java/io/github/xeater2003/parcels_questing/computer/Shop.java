package io.github.xeater2003.parcels_questing.computer;

import io.github.xeater2003.parcels_questing.ModRegistry;
import io.github.xeater2003.parcels_questing.data.Offer;
import io.github.xeater2003.parcels_questing.data.QuestData;
import io.github.xeater2003.parcels_questing.item.PackageItem;
import io.github.xeater2003.parcels_questing.mail.Mail;
import io.github.xeater2003.parcels_questing.progress.Contracts;
import io.github.xeater2003.parcels_questing.progress.Friendship;
import io.github.xeater2003.parcels_questing.progress.TeamProgress;
import io.github.xeater2003.parcels_questing.progress.Teams;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Buying offers. Goods are delivered to the mailbox the next morning. */
public final class Shop {
    private Shop() {
    }

    public static boolean available(TeamProgress team, Offer offer) {
        return team.unlockAll || team.level() >= offer.levelRequirement();
    }

    /** The price after the team's friendship discount. */
    public static long price(TeamProgress team, Offer offer) {
        return offer.price() - offer.price() * Friendship.discount(team) / 100;
    }

    /** Returns what to tell the buyer. */
    public static String buy(Contracts team, UUID offerId) {
        Offer offer = QuestData.get().offers().stream().filter(o -> o.id().equals(offerId)).findFirst().orElse(null);
        if (offer == null) return "That offer no longer exists";
        if (!available(team.progress, offer)) return "Insufficient Level";
        long price = price(team.progress, offer);
        if (team.progress.money < price) return "Insufficient Balance";
        int copies = offer.forEveryMember() ? Teams.byId(team.teamId).map(t -> t.getMembers().size()).orElse(1) : 1;
        List<ItemStack> goods = new ArrayList<>();
        for (int i = 0; i < Math.max(1, copies); i++) goods.addAll(Mail.stacks(offer.item(), team.server.registryAccess()));
        if (goods.isEmpty()) return "That item isn't installed";
        team.setMoney(team.progress.money - price);
        int size = ModRegistry.PARCEL.get().slots;
        for (int i = 0; i < goods.size(); i += size) {
            team.progress.deliveries.add(PackageItem.sealed(false, goods.subList(i, Math.min(i + size, goods.size())), "Shop"));
        }
        team.progress.changed();
        return "Ordered! It arrives tomorrow morning.";
    }

    /** Puts everything ordered into the mailbox. */
    public static int deliver(TeamProgress team) {
        int parcels = team.deliveries.size();
        team.deliveries.forEach(stack -> Mail.deliver(team, stack));
        team.deliveries.clear();
        if (parcels > 0) team.changed();
        return parcels;
    }
}
