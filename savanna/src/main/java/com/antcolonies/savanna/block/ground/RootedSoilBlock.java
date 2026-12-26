package com.antcolonies.savanna.block.ground;

import com.antcolonies.cubes.DugAway;
import com.antcolonies.savanna.block.TreeRootsBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/**
 * The soil under our own trees ({@code tree/RootedGround}), full of thin roots. Dug by a player, blown up, or dug in cubes by
 * the driver ants, it leaves some of them hanging in its place ({@link TreeRootsBlock#letDown}). Not when termites or Matabele
 * ants take it out of the world: a root in a gallery would be a cell that is not dug, to them. A block of our own and not
 * Minecraft's rooted dirt, which it looks like: that one lies in Minecraft's own places too, and nothing changes there.
 */
public class RootedSoilBlock extends Block implements DugAway {
    public RootedSoilBlock(Properties properties) {
        super(properties);
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        boolean gone = super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        if (gone && level instanceof ServerLevel server) {
            dugAway(server, pos);
        }
        return gone;
    }

    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        super.onBlockExploded(state, level, pos, explosion);
        if (level instanceof ServerLevel server) {
            dugAway(server, pos);
        }
    }

    @Override
    public void dugAway(ServerLevel level, BlockPos pos) {
        TreeRootsBlock.letDown(level, pos.immutable());
    }
}
