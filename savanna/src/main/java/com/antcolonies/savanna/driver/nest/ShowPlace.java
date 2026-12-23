package com.antcolonies.savanna.driver.nest;

import java.util.List;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.curtain.CurtainRoom;
import com.antcolonies.savanna.curtain.LivingCurtain;
import com.antcolonies.savanna.entity.DriverAntQueenEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Where the bank with the tree and the window ({@link CurtainRoom}) may be put by a command, and what has to go for it. The
 * bank takes the place of all that stands there, so it is looked at first: a chest, anything a player or a village plainly
 * built, or another colony, and nothing is touched. (The bank brings all the soil a nest needs, so where it may stand the
 * nest fits too; a game test asks that of many seeds.)
 */
public final class ShowPlace {
    /** What nobody finds in open land ({@code data/antcolonies/tags/block/plainly_built.json}). */
    private static final TagKey<Block> BUILT = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "plainly_built"));
    /** An older driver ant colony this near gives way (blocks). */
    private static final int NEAR = 24;
    /** How far from its middle the bank reaches (blocks). */
    private static final int BANK = 16;
    /** So far round its middle another colony's mound or hill may stand (blocks). */
    private static final int MOUND = 13;

    private ShowPlace() {
    }

    /**
     * The open block on the ground so many blocks ahead: as high as the ground under who asks, lower where the land falls
     * away. Never as high as a crown one stands or flies over; where such a bank stands already, at that one's foot, also for
     * somebody who stands on top of it.
     */
    public static BlockPos ahead(ServerLevel level, BlockPos feet, Direction ahead, int blocks) {
        for (Colony old : ColonyManager.get(level).getColonies()) {
            DriverHome home = old.getSpecies().equals(SavannaSpecies.DORYLUS) ? DriverHome.of(old).orElse(null) : null;
            if (home != null && home.plan() != null && home.isShown() && overlaps(home.plan().ground(), feet, feet.relative(ahead, blocks))) {
                return feet.relative(ahead, blocks).atY(home.plan().ground().getY() - DriverShow.TOP);
            }
        }
        for (LivingCurtain curtain : level.getEntitiesOfClass(LivingCurtain.class, new AABB(feet).inflate(NEAR), one -> !one.hasColony() && overlaps(one.blockPosition(), feet, feet.relative(ahead, blocks)))) {
            return feet.relative(ahead, blocks).atY(curtain.blockPosition().getY());
        }
        BlockPos own = feet;
        while (own.getY() > level.getMinBuildHeight() + 1 && (isOpen(level, own.below()) || isTree(level.getBlockState(own.below())))) {
            own = own.below();
        }
        BlockPos at = own.relative(ahead, blocks);
        while (at.getY() > level.getMinBuildHeight() + 1 && isOpen(level, at.below())) {
            at = at.below();
        }
        return at;
    }

    /** Whether one who stands at {@code feet} and builds at {@code to} is on or at the bank whose middle is there. */
    private static boolean overlaps(BlockPos bank, BlockPos feet, BlockPos to) {
        return Math.abs(bank.getY() - feet.getY()) < NEAR && Math.min(Math.hypot(bank.getX() - feet.getX(), bank.getZ() - feet.getZ()), Math.hypot(bank.getX() - to.getX(), bank.getZ() - to.getZ())) <= BANK;
    }

    private static boolean isOpen(ServerLevel level, BlockPos at) {
        return level.getBlockState(at).getCollisionShape(level, at).isEmpty();
    }

    private static boolean isTree(BlockState state) {
        return DriverSite.isWood(state) || state.is(BlockTags.LEAVES);
    }

    /** Why the bank may not be put there; empty if it may. Nothing is changed. */
    public static String whyNot(ServerLevel level, BlockPos foot, Direction front) {
        if (!LandReady.box(level, foot.getX() - CurtainRoom.REACH, foot.getZ() - CurtainRoom.REACH, foot.getX() + CurtainRoom.REACH, foot.getZ() + CurtainRoom.REACH)) {
            return "the land is not loaded yet, try again in a moment.";
        }
        List<BlockPos> takes = CurtainRoom.takes(level, foot, front);
        for (BlockPos at : takes) {
            if (level.isOutsideBuildHeight(at)) {
                return "the world ends too near above or below here.";
            }
            BlockState state = level.getBlockState(at);
            if (state.isAir()) {
                continue;
            }
            BlockEntity holds = level.getBlockEntity(at);
            if (holds instanceof Container || state.is(BUILT)) {
                return "something is built here (" + state.getBlock().getName().getString() + " at " + at.toShortString()
                        + "), and the bank would take its place. It needs open ground, about 30 blocks wide and 28 deep. Nothing was changed.";
            }
        }
        for (Colony colony : ColonyManager.get(level).getColonies()) {
            BlockPos at = colony.getCenter();
            if (!colony.getSpecies().equals(SavannaSpecies.DORYLUS) && Math.abs(at.getY() - foot.getY()) < NEAR && Math.hypot(at.getX() - foot.getX(), at.getZ() - foot.getZ()) < NEAR + CurtainRoom.REACH
                    && takes.stream().anyMatch(cell -> Math.hypot(cell.getX() - at.getX(), cell.getZ() - at.getZ()) <= MOUND)) {
                return "another colony lives there, at " + at.toShortString() + ". Nothing was changed.";
            }
        }
        return "";
    }

    /** The driver ants that lived here end, and an older look at a queen and her curtain goes with them. What went, in words (empty: nothing). */
    public static String clear(ServerLevel level, BlockPos foot) {
        int ended = 0;
        for (Colony old : List.copyOf(ColonyManager.get(level).getColonies())) {
            if (old.getSpecies().equals(SavannaSpecies.DORYLUS) && old.getCenter().closerThan(foot, NEAR)) {
                ColonyManager.get(level).kill(level, old);
                ended++;
            }
        }
        AABB about = new AABB(foot).inflate(CurtainRoom.REACH);
        level.getEntitiesOfClass(LivingCurtain.class, about).forEach(LivingCurtain::discard);
        level.getEntitiesOfClass(DriverAntQueenEntity.class, about, queen -> queen.getColonyId() == null || ColonyManager.get(level).getColony(queen.getColonyId()) == null).forEach(DriverAntQueenEntity::discard);
        return ended == 0 ? "" : ended == 1 ? " The driver ant colony that lived here is gone, this takes its place." : " The " + ended + " driver ant colonies that lived here are gone, this takes their place.";
    }
}
