package com.antcolonies.savanna.gametest;

import static com.antcolonies.gametest.TestScenes.MIDDLE;
import static com.antcolonies.gametest.TestScenes.SURFACE;

import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyParts;
import com.antcolonies.fight.DefenceNumbers;
import com.antcolonies.fight.NestDefence;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.gametest.TestScenes;
import com.antcolonies.registry.ModEffects;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.NewLandMounds;
import com.antcolonies.savanna.command.MatabeleCommands;
import com.antcolonies.savanna.entity.MatabeleEntity;
import com.mojang.authlib.GameProfile;

import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Matabele nest's defence against a player (M8 step 2e, {@code fight.NestDefence}), one scene: a colony of 10 in a
 * dead mound and a player in survival mode. Standing near the nest provokes nobody, nor does a player in creative mode
 * on the entrance; a survival player on the entrance brings a few ants out to look, who sting only once the player has
 * stayed 3 s, jumping or not (BUGS 79) (the sting hurts and leaves the pain); far off, out of reach, the defence ends and the ants go home;
 * hitting one provokes the colony, and breaking the nest brings out a whole wave.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class MatabeleDefenceTests {

    /**
     * A block of the nest a player could break: solid, round the entrance, one the game counts as the nest's
     * ({@link NestDefence#isNest}), the nearest the entrance first. (BUGS 100: the first solid block of a box round the
     * entrance was at times its corner, 3.5 blocks off, past the nest's 3-block radius: no provocation, no wave.)
     */
    private static BlockPos nestBlock(ServerLevel level, Colony colony, NestDefence defence, DefenceNumbers numbers) {
        BlockPos entrance = colony.getCenter();
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(entrance.offset(-2, -2, -2), entrance.offset(2, 1, 2))) {
            if (!level.getBlockState(pos).isAir() && level.getBlockState(pos).getDestroySpeed(level, pos) >= 0
                    && defence.isNest(level, pos, numbers) && (best == null || pos.distSqr(entrance) < best.distSqr(entrance))) {
                best = pos.immutable();
            }
        }
        return best;
    }

    /** Where a player stands on the entrance: the ground next to the chimney's open top. */
    static BlockPos beside(ServerLevel level, BlockPos entrance) {
        for (BlockPos pos : new BlockPos[] {entrance.east(), entrance.west(), entrance.north(), entrance.south()}) {
            BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, pos);
            if (Math.abs(top.getY() - entrance.getY()) <= 2) {
                return top;
            }
        }
        return entrance;
    }

    static void stand(ServerPlayer player, BlockPos at) {
        player.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
    }

    /** A mock player in survival mode (the game's own test player plays in creative, which the ants ignore). */
    static ServerPlayer survivalPlayer(GameTestHelper helper) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-survival-player"), false);
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return false;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        // A new player cannot be hurt for its first 3 s, counted down only while it ticks (a test player never does).
        net.neoforged.fml.util.ObfuscationReflectionHelper.setPrivateValue(ServerPlayer.class, player, 0, "spawnInvulnerableTime");
        return player;
    }
}
