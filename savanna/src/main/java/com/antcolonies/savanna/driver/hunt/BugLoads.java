package com.antcolonies.savanna.driver.hunt;

import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.load.CarriedLoad;
import com.antcolonies.entity.load.LoadKind;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.driver.life.DriverFood;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

import org.jetbrains.annotations.Nullable;

/**
 * A part of a cut up bug in a driver ant's jaws (docs/plans/driver-ants-behaviour.md, step 3): a row of its own in the list of loads, so that no
 * nurse takes it for bread. The item is never seen; how many there are is what the part is worth as food, and its data say which part it is.
 */
public final class BugLoads {
    private static final String SAVED = "CarryingBugPart";

    public static final LoadKind PART = LoadKind.signUp(new LoadKind(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "bug_part"),
            (tag, load, registries) -> tag.put(SAVED, load.item().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()),
            (tag, registries) -> read(tag.getCompound(SAVED)) instanceof Held held ? load(held) : null,
            (level, colony, carrier, load) -> { // (the colony may be null: a plain ant's)
                if (held(load) instanceof Held held) {
                    BugInPieces.lay(level, held, carrier.position(), carrier.yBodyRot, false);
                }
            })
            // (a carrier who goes into the colony's numbers walked home with it)
            .foldsAs((level, colony, count) -> DriverFood.of(colony).ifPresent(food -> food.add(count))));

    /** Which part of which bug. */
    public record Held(String look, PreyBug bug, int coat, float size, PreyBug.Part part) {
    }

    private BugLoads() {
    }

    /** Signs the row up (called once at start, before any save is read; the first use of the class does it). */
    public static void signUp() {
    }

    public static CarriedLoad load(Held held) {
        CompoundTag tag = new CompoundTag();
        tag.putString("look", held.look);
        tag.putInt("coat", held.coat);
        tag.putFloat("size", held.size);
        tag.putInt("bit", held.part.bit());
        ItemStack item = new ItemStack(Items.BONE, held.part.worth());
        item.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return CarriedLoad.of(PART, item);
    }

    @Nullable
    private static Held read(CompoundTag tag) {
        String look = tag.getString("look");
        PreyBug bug = look.isEmpty() ? null : PreyBug.of(look);
        int bit = tag.getInt("bit");
        return bug == null || bit < 0 || bit >= bug.parts().size() ? null : new Held(look, bug, tag.getInt("coat"), tag.getFloat("size"), bug.parts().get(bit));
    }

    /** The part this load is; null if it is something else (both sides). */
    @Nullable
    @SuppressWarnings("deprecation") // (only read, never changed: it is asked for every frame)
    public static Held held(CarriedLoad load) {
        return load.is(PART) ? read(load.item().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).getUnsafe()) : null;
    }

    @Nullable
    public static Held heldBy(AbstractAntEntity ant) {
        return held(ant.getLoad());
    }
}
