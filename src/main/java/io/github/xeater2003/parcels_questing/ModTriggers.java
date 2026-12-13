package io.github.xeater2003.parcels_questing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Optional;

/** Advancement triggers: team level reached, computer age reached, contract accepted on the computer. */
public final class ModTriggers {
    private static final DeferredRegister<CriterionTrigger<?>> TRIGGERS =
            DeferredRegister.create(Registries.TRIGGER_TYPE, ParcelsQuesting.MOD_ID);

    /** One class for all three; "level" is only used by level_reached. */
    public static class Trigger extends SimpleCriterionTrigger<Trigger.Instance> {
        public record Instance(Optional<ContextAwarePredicate> player, int level)
                implements SimpleCriterionTrigger.SimpleInstance {
            static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
                    EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
                    Codec.INT.optionalFieldOf("level", 0).forGetter(Instance::level)).apply(i, Instance::new));
        }

        @Override
        public Codec<Instance> codec() {
            return Instance.CODEC;
        }

        public void fire(ServerPlayer player, int level) {
            trigger(player, instance -> level >= instance.level());
        }
    }

    public static final DeferredHolder<CriterionTrigger<?>, Trigger> LEVEL = TRIGGERS.register("level_reached", Trigger::new);
    public static final DeferredHolder<CriterionTrigger<?>, Trigger> COMPUTER_AGE = TRIGGERS.register("computer_age", Trigger::new);
    public static final DeferredHolder<CriterionTrigger<?>, Trigger> COMPUTER_ACCEPT =
            TRIGGERS.register("computer_accept", Trigger::new);

    private ModTriggers() {
    }

    static void register(IEventBus bus) {
        TRIGGERS.register(bus);
    }
}
