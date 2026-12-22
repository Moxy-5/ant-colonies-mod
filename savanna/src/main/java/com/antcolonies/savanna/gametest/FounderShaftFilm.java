package com.antcolonies.savanna.gametest;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.sandbox.TermiteFoundingScene;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.minecraft.commands.Commands;
import java.util.UUID;

/** Developer camera only. Fresh film world, elevated plot with a transparent viewing wall. */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class FounderShaftFilm {
    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        if (!System.getProperty("antcolonies.film", "").endsWith("founder_shaft.film")) return;
        e.getDispatcher().register(Commands.literal("filmfounders").requires(s -> s.hasPermission(4)).executes(ctx -> {
            var level = ctx.getSource().getLevel();
            var origin = new BlockPos(0,-48,0);
            if (!level.getServer().isSingleplayer() || !level.isEmptyBlock(origin.below())) return 0;
            TermiteFoundingScene.start(level,origin,UUID.randomUUID());
            for (int y = -1; y >= -3; y--)
                for (int x = -1; x <= 1; x++)
                    level.setBlock(origin.offset(x,y,1), Blocks.GLASS.defaultBlockState(), 2);
            return 1;
        }));
    }
}

