package com.antcolonies.savanna.block.plant;

import java.util.function.Supplier;

import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.lily.LilyYoungBlock;

import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** A woodland bush's sprout or young bush ({@link LilyYoungBlock}, with the bushes' three forms). */
public class WoodlandBushYoungBlock extends LilyYoungBlock {
    public WoodlandBushYoungBlock(Supplier<? extends GrownLilyBlock> grown, String size, Properties properties) {
        super(grown, size, properties);
    }

    @Override
    public IntegerProperty shapeProperty() {
        return WoodlandBushBlock.SHAPE3;
    }
}
