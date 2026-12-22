package com.antcolonies.savanna.animal;

import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;

/**
 * The in-game camera's scene of a crocodile holding an animal GeckoLib draws (review R4-26, 2026-11-28; development
 * only, nothing is built unless the camera asks for {@code stage croc_holds_buffalo}): no animal of the mod is yet
 * dragged or rolled by a crocodile (the bullfrog is small prey, shaken and swallowed whole; the buffalo, the lion and
 * the hippo are not its prey), so the scene sets it up by hand: a still crocodile in a pool with a buffalo in its jaws,
 * the death roll every 4 seconds and the tug of war's struggle between rolls. Here, beside the crocodile, for its
 * jaws and roll (not part of what the game itself does).
 */
public final class CrocodileFilmStage {
    /** One round: the roll (its 2 s), held a moment, the struggle, held (ticks). */
    private static final int ROUND = 80, STRUGGLE_FROM = 45, STRUGGLE_TO = 75;

    private CrocodileFilmStage() {
    }

    public static void signUp() {
        com.antcolonies.debug.FilmStages.signUp("croc_holds_buffalo", (level, corner) -> build(level, corner));
    }

    private static Runnable build(ServerLevel level, BlockPos corner) {
        // a pool 12 by 8, 2 deep, its surface level with the ground round it
        for (int x = -2; x <= 13; x++) {
            for (int z = -2; z <= 9; z++) {
                boolean pool = x >= 0 && x < 12 && z >= 0 && z < 8;
                for (int y = -3; y <= 4; y++) {
                    BlockPos p = corner.offset(x, y, z);
                    level.setBlockAndUpdate(p, y < -2 ? Blocks.DIRT.defaultBlockState()
                            : y < 0 ? (pool ? Blocks.WATER.defaultBlockState() : Blocks.DIRT.defaultBlockState())
                            : y == 0 && !pool ? Blocks.GRASS_BLOCK.defaultBlockState() : y == 0 ? Blocks.WATER.defaultBlockState()
                            : Blocks.AIR.defaultBlockState());
                }
            }
        }
        CrocodileEntity croc = SavannaEntities.CROCODILE.get().spawn(level, corner.offset(6, -1, 4), MobSpawnType.COMMAND);
        BuffaloEntity buffalo = SavannaEntities.BUFFALO.get().spawn(level, corner.offset(3, 1, 4), MobSpawnType.COMMAND);
        if (croc == null || buffalo == null) {
            return null;
        }
        croc.setNoAi(true);
        croc.setPersistenceRequired();
        croc.setYRot(90.0F);
        croc.yBodyRot = 90.0F;
        croc.setCustomName(net.minecraft.network.chat.Component.literal("film-croc"));
        buffalo.setNoAi(true);
        buffalo.setPersistenceRequired();
        buffalo.setCustomName(net.minecraft.network.chat.Component.literal("film-buffalo"));
        croc.grab(buffalo);
        int[] ticks = {0};
        return () -> {
            if (!croc.isAlive() || croc.held() == null) {
                return;
            }
            int t = ticks[0]++ % ROUND;
            if (t == 0) {
                croc.setJaws(CrocodileEntity.JAWS_HOLD);
                croc.startRoll();
            } else if (t == CrocodileEntity.ROLL_TICKS) {
                croc.endRoll();
            } else if (t == STRUGGLE_FROM) {
                croc.setJaws(CrocodileEntity.JAWS_DRAG);
            } else if (t == STRUGGLE_TO) {
                croc.setJaws(CrocodileEntity.JAWS_HOLD);
            }
        };
    }
}
