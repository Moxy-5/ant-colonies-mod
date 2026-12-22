package com.antcolonies.savanna.entity;

import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.load.CarriedLoad;
import com.antcolonies.entity.load.LoadKind;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.PreyPile;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.registry.SavannaItems;
import com.antcolonies.savanna.sandbox.Phase7PreyTrace;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

/**
 * The Matabele ants' own loads (Project Apex T3: a new load is a row in its species mod). M8 step 1e: termite leftovers
 * on their way out to the heap by the entrance ({@code CarryRemainsGoal}); a carrier that dies holding them leaves the
 * job to the numbers, its layer laid on the heap out of sight. M8 step 3c: a bundle of paralysed termites on its way
 * home from a raid ({@code colony.Raid}, {@code BringPreyGoal}), held as that many prey items; a carrier that dies
 * holding them drops them: they lie stung where it fell (the raid code review, finding 18; before, they vanished). Drawn in
 * {@code client.SavannaClientEvents}.
 */
public final class MatabeleLoads {
    public static final LoadKind TERMITE_REMAINS = LoadKind.signUp(LoadKind.flag(
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "termite_remains"), "CarryingTermiteRemains",
            (level, colony, carrier, load) -> colony.part(SavannaParts.PREY_PILE).ifPresent(PreyPile::loadDropped))
            .foldsAs((level, colony, count) -> colony.part(SavannaParts.PREY_PILE).ifPresent(PreyPile::loadDropped)));

    private static final String TRACE = "Phase7PreyWitness";

    /** Saved as the same count, with optional bounded provenance on a witnessed Phase 7 specimen. */
    public static final LoadKind TERMITES = LoadKind.signUp(new LoadKind(
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "termites"),
            (tag, load, registries) -> {
                tag.putInt("CarryingTermites", load.item().getCount());
                var capture = witnessedPrey(load);
                if (capture != null) tag.put(TRACE, capture.save());
            },
            (tag, registries) -> tag.getInt("CarryingTermites") > 0 ? termites(tag.getInt("CarryingTermites"),
                    tag.contains(TRACE, Tag.TAG_COMPOUND) ? Phase7PreyTrace.Capture.load(tag.getCompound(TRACE)) : null) : null,
            MatabeleLoads::dropTermites)
            // (A carrier folded into the numbers walked home with them: counted into the prey pile; review R1-28.)
            .foldsAs((level, colony, count) -> colony.part(SavannaParts.PREY_PILE)
                    .ifPresent(pile -> pile.bringInCounted(level.getGameTime(), count))));

    /**
     * The raid code review, finding 18: a carrier dying on the way home drops the stung termites it held where it died,
     * as real Megaponera's prey falls from a killed raider's jaws: each lies there paralysed (a termite worker of no
     * colony; the bundle does not say which kind, and raids take the workers first, Frank 2017), to be picked up by
     * another raider or to die of the venom in a day.
     */
    private static void dropTermites(ServerLevel level, com.antcolonies.colony.Colony colony, AbstractAntEntity carrier, CarriedLoad load) {
        int count = load.item().getCount();
        Phase7PreyTrace.observationLost(level, witnessedPrey(load));
        for (int i = 0; i < count; i++) {
            TermiteWorkerEntity termite = com.antcolonies.savanna.registry.SavannaEntities.TERMITE_WORKER.get().create(level);
            if (termite == null) {
                return;
            }
            double angle = i * 2.39996; // (the golden angle: spread a little round where it fell)
            double radius = count == 1 ? 0.0 : 0.3 + 0.15 * i;
            termite.moveTo(carrier.getX() + Math.cos(angle) * radius, carrier.getY(), carrier.getZ() + Math.sin(angle) * radius,
                    carrier.getRandom().nextFloat() * 360.0F, 0.0F);
            level.addFreshEntity(termite);
            termite.fallParalysedNow();
        }
        com.antcolonies.savanna.SavannaMod.LOGGER.info("[raid] a carrier died at {}: its {} stung termite(s) fall there",
                carrier.blockPosition().toShortString(), count);
    }

    /** A bundle of this many paralysed termites. */
    public static CarriedLoad termites(int count) {
        return termites(count, null);
    }

    public static CarriedLoad termites(int count, @Nullable Phase7PreyTrace.Capture capture) {
        var prey = new ItemStack(SavannaItems.PARALYSED_TERMITE.get(), Math.max(1, count));
        if (capture != null && count > 0 && count <= 64) {
            var tag = new CompoundTag();
            tag.put(TRACE, capture.save());
            prey.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
        return CarriedLoad.of(TERMITES, prey);
    }

    public static @Nullable Phase7PreyTrace.Capture witnessedPrey(CarriedLoad load) {
        if (load.kind() != TERMITES || load.item().getCount() <= 0 || load.item().getCount() > 64) return null;
        var data = load.item().get(DataComponents.CUSTOM_DATA);
        return data == null ? null : Phase7PreyTrace.Capture.load(data.copyTag().getCompound(TRACE));
    }

    /** How many termites this insect holds in its jaws (0: none). */
    public static int termitesHeldBy(AbstractAntEntity ant) {
        return ant.isCarrying(TERMITES) ? ant.getLoad().item().getCount() : 0;
    }

    private MatabeleLoads() {
    }

    /** Signs the rows above up (called once at start, before any save is read; the first use of the class does it). */
    public static void signUp() {
    }
}
