package com.antcolonies.savanna.registry;

import com.antcolonies.savanna.SavannaMod;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;

/** The savanna's own tags (the split, step S6: moved out of the framework's {@code ModTags}). */
public class SavannaTags {
    /** Creatures that walk through the termite hole block (data/antcolonies/tags/entity_type/passes_termite_holes.json). */
    public static final TagKey<EntityType<?>> PASSES_TERMITE_HOLES = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "passes_termite_holes"));

    /**
     * Creatures small enough to crawl through the 6-pixel channel of a termite tunnel, a hollow spire piece or a chimney
     * mouth's tube (data/antcolonies/tags/entity_type/fits_termite_tunnels.json): termite workers, not soldiers.
     */
    public static final TagKey<EntityType<?>> FITS_TERMITE_TUNNELS = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "fits_termite_tunnels"));

    /**
     * Creatures that walk through savanna mud unslowed (savanna mud, 2026-11-21;
     * data/antcolonies/tags/entity_type/mud_adapted.json): the river animals that live in it.
     */
    public static final TagKey<EntityType<?>> MUD_ADAPTED = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "mud_adapted"));

    /**
     * Animals whose tread shakes the ground (data/antcolonies/tags/entity_type/heavy_tread.json): one beside a king baboon
     * spider's burrow sends it down its hole (the spider clips plan's step 5, 2026-12-05): the buffalo and the hippo.
     */
    public static final TagKey<EntityType<?>> HEAVY_TREAD = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "heavy_tread"));

    /**
     * Lying wood a Matabele colony nests under (M8 step 1d; data/antcolonies/tags/block/matabele_nest_logs.json): the dead
     * trees' logs, and any log, so a player can lay one down.
     */
    public static final TagKey<Block> MATABELE_NEST_LOGS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "matabele_nest_logs"));

    /**
     * What a Matabele major bites open to reach termites (M8 step 2b; data/antcolonies/tags/block/matabele_breaks_open.json):
     * the termites' mud (sheeting, casts), never the ground itself and never the mound (raid flow, 2026-11-06: real majors
     * break open the termites' soil sheeting over a feeding site; they do not dig down through the ground, so grass and
     * dirt left this tag; a Matabele shut in may still bite dirt to get out, {@code MatabeleEntity.mayBiteOut}).
     */
    /** The beds a tilapia male may fan his nest pit out of (silt, mud and sand; animal life cycle step 2). */
    public static final TagKey<Block> TILAPIA_NEST_GROUND = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "tilapia_nest_ground"));

    /** What a falling giant tree does not break although it is softer than stone: a termite mound and what lies in it (review R7-11). */
    public static final TagKey<Block> STOPS_FALLING_TREES = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "stops_falling_trees"));
    public static final TagKey<Block> MATABELE_BREAKS_OPEN = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "matabele_breaks_open"));

    /**
     * Plants a crouched lion hides in (the hunt rework, 2026-11-28; data/antcolonies/tags/block/lion_cover.json): the tall
     * grasses and reeds, as tall as a lioness creeping. A buffalo sees a lion creeping there only half as far, and a frozen
     * one there never ({@code BuffaloEntity.seesLion}).
     */
    public static final TagKey<Block> LION_COVER = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "lion_cover"));

    /**
     * Tall cover a scrub hare lies up in by day (2026-11-28; data/antcolonies/tags/block/hare_cover.json): tall grass, big
     * ferns, tall dry grass, dead bushes ({@code ScrubHareGoals.coverAt}).
     */
    public static final TagKey<Block> HARE_COVER = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "hare_cover"));

    /** Rock with cracks the rocky steppe's plants root in: a kopje's stones, flat granite, Minecraft's own stone (2026-12-15; tags/block/plants_root_in_rock.json). */
    public static final TagKey<Block> PLANTS_ROOT_IN_ROCK = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "plants_root_in_rock"));

    /** What the highland rivers' small plants root in: earth, sand and gravel, and all the rock of the steppe and its rivers (2026-12-17; tags/block/river_plants_root_in.json). */
    public static final TagKey<Block> RIVER_PLANTS_ROOT_IN = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "river_plants_root_in"));
}
