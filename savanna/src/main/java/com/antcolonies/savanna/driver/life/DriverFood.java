package com.antcolonies.savanna.driver.life;

import java.util.List;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.NurseFood;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The driver ants' food: one saved number, no block and no store room (real ones store nothing: prey is laid down beside
 * the young and eaten there). The colony part {@code driver_food}, also the nurses' food.
 */
public final class DriverFood implements NurseFood {
    /** What a colony starts with, and the most it counts (my picks). */
    private static final int START = 60, MOST = 400;
    /** Away with no player near, a crumb comes in this often (seconds). */
    private static final int AWAY_SECONDS = 10;

    private final Colony colony;
    private int count = START;
    private int awaySeconds;

    public DriverFood(Colony colony) {
        this.colony = colony;
        // (only where it is truly theirs: loading any other colony makes one of every part for a moment, Colony.skipUnused)
        if (colony.profile().parts().contains("driver_food")) {
            colony.setHungerOn(false); // the workers' own hunger: not yet (the field starts as true and is not saved)
        }
    }

    public static Optional<DriverFood> of(Colony colony) {
        return colony.part(SavannaParts.DRIVER_FOOD);
    }

    public int count() {
        return count;
    }

    public void add(int pieces) {
        count = Mth.clamp(count + pieces, 0, MOST);
    }

    public void tickAway(ServerLevel level) {
        if (++awaySeconds >= AWAY_SECONDS) {
            awaySeconds = 0;
            add(1);
        }
    }

    @Nullable
    private BlockPos spot(Level level, RandomSource random) {
        List<BlockPos> cells = colony.nest().getNurseryCells(level);
        return cells.isEmpty() ? null : cells.get(random.nextInt(cells.size()));
    }

    @Override
    public int available(Level level) {
        return count;
    }

    @Override
    @Nullable
    public BlockPos findFood(Level level, RandomSource random) {
        return count > 0 ? spot(level, random) : null;
    }

    @Override
    public ItemStack takeFoodAt(Level level, BlockPos spot, boolean wantRich) {
        if (count <= 0) {
            return ItemStack.EMPTY;
        }
        count--;
        return piece();
    }

    @Override
    @Nullable
    public BlockPos pickReturnSpot(Level level, RandomSource random) {
        return spot(level, random);
    }

    @Override
    public boolean putBack(Level level, BlockPos spot, boolean rich) {
        add(1);
        return true;
    }

    @Override
    public boolean addPieceAt(Level level, BlockPos spot) {
        return true; // (nothing lies there to see: the number is all there is)
    }

    @Override
    public boolean removePieceAt(Level level, BlockPos spot) {
        return true;
    }

    @Override
    public void forget(int pieces) {
    }

    @Override
    public boolean putDownWhereItStands(Level level, AbstractAntEntity ant) {
        add(1);
        return true;
    }

    @Override
    public int counted(ServerLevel level) {
        return count;
    }

    @Override
    public boolean takeCounted(boolean wantRich) {
        add(-1);
        return false;
    }

    @Override
    public void countedIn(boolean rich) {
        add(1);
    }

    @Override
    public ItemStack piece() {
        return new ItemStack(SavannaItems.PARALYSED_TERMITE.get());
    }

    public void save(CompoundTag tag) {
        tag.putInt("driver_food", count);
    }

    public void load(CompoundTag tag) {
        if (tag.contains("driver_food")) {
            count = tag.getInt("driver_food");
        }
    }
}
