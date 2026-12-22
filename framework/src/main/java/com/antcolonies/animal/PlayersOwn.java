package com.antcolonies.animal;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.animal.Bucketable;

/**
 * The one rule for "this one is the player's own", which every hunter asks before it takes an animal (reviews R9-5,
 * R21-11, R21-36): tamed or otherwise owned (also the mounts Minecraft keeps as a different kind of "tame"), named with a
 * name tag, let out of a bucket, on a lead, or saddled.
 */
public final class PlayersOwn {
    private PlayersOwn() {
    }

    public static boolean is(Entity e) {
        return named(e) || e instanceof OwnableEntity owned && owned.getOwnerUUID() != null
                || e instanceof Bucketable fish && fish.fromBucket()
                || e instanceof Mob mob && mob.isLeashed()
                || e instanceof Saddleable ridden && ridden.isSaddled();
    }

    /** Named by a player: the camera's scenes name their animals too ("film-calf", "film:clip"), and those stay prey. */
    private static boolean named(Entity e) {
        return e.getCustomName() != null && !e.getCustomName().getString().startsWith("film-")
                && !e.getCustomName().getString().startsWith("film:");
    }
}
