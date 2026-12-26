package com.antcolonies.savanna.client.curtain;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.curtain.CurtainPlan;
import com.antcolonies.savanna.curtain.CurtainPlan.Size;
import com.antcolonies.savanna.species.InsectSizes;
import com.mojang.logging.LogUtils;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;

/**
 * The curtain's ants in all their ready poses ({@link AntMesh}): each size near and far, and the brood on the floor. Made on
 * the first frame a curtain is seen, one model a frame, and again when the game's resources or a shader pack change
 * (another picture format). Given back when the player leaves the world.
 */
final class CurtainMeshes {
    private static final Logger LOG = LogUtils.getLogger();
    /** The pose names of the ant's own walk, and standing. */
    static final String WALK = "~walk", STAND = "~stand", TEND = "~tend", LAY = "~lay";
    static final String QUEEN = "driver_ant_queen";
    private static final float QUEEN_SCALE = InsectSizes.DRIVER_ANT_QUEEN.length() / 32.13F;
    private static final int WALK_FRAMES = 16;
    private static final AntMesh.Frames STILL = new AntMesh.Frames(List.of(b -> null), 1.0F, true);
    static final List<String> BROOD = List.of("driver_ant_egg", "driver_ant_grub_hatchling", "driver_ant_grub", "driver_ant_grub_mature",
            "driver_ant_pupa_small", "driver_ant_pupa");

    private final Map<Size, AntMesh> near = new EnumMap<>(Size.class), far = new EnumMap<>(Size.class);
    private final Map<String, AntMesh> brood = new HashMap<>();
    private final Map<String, BakedGeoModel> madeOf = new HashMap<>();
    private boolean shaders;
    private boolean failed;

    /** Whether everything can be drawn; makes at most one model a call. */
    boolean ready(boolean shadersOn) {
        if (shaders != shadersOn) {
            close();
            shaders = shadersOn;
        }
        for (Map.Entry<String, BakedGeoModel> e : madeOf.entrySet()) {
            BakedGeoModel now = GeckoLibCache.getBakedModels().get(AntMesh.geo(e.getKey()));
            if (now != null && now != e.getValue()) {
                close();                        // the game's resources were read again
                break;
            }
        }
        if (failed) {
            return false;
        }
        try {
            for (Size size : Size.values()) {
                if (!near.containsKey(size)) {
                    return make(size, size.model, near);
                }
                if (size != Size.SMALL && size != Size.GRUB && !far.containsKey(size)) {
                    return make(size, size.model + "_far", far);
                }
            }
            if (!brood.containsKey(QUEEN)) {
                BakedGeoModel model = model(QUEEN);
                var clips = GeckoLibCache.getBakedAnimations().get(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "animations/entity/" + QUEEN + ".animation.json"));
                Animation idle = clips == null ? null : clips.getAnimation("idle"), lay = clips == null ? null : clips.getAnimation("lay");
                if (model != null) {
                    AntMesh.Frames rest = idle == null ? STILL : AntMesh.of(idle);
                    brood.put(QUEEN, new AntMesh(model, QUEEN, QUEEN_SCALE, Map.of(STAND, rest, LAY, lay == null ? rest : AntMesh.of(lay)), shaders));
                }
                return false;
            }
            for (String name : BROOD) {
                if (!brood.containsKey(name)) {
                    BakedGeoModel model = model(name);
                    if (model != null) {
                        brood.put(name, new AntMesh(model, name, Size.SOLDIER.scale, Map.of(STAND, STILL), shaders));
                    }
                    return false;
                }
            }
        } catch (RuntimeException e) {
            failed = true;                      // once in the log, not every frame
            LOG.error("Living curtain: its ants cannot be made ready to draw", e);
            return false;
        }
        return true;
    }

    /** From so many moments of a quiet pose there is a ready way to its staring twin. */
    private static final int MOMENTS = 4;

    /** Whether a soldier in this pose can look up at somebody. */
    static boolean stares(Size size, String pose) {
        return CurtainPlan.current().poses.getOrDefault(size, Map.of()).containsKey(pose + CurtainPlan.STARE);
    }

    /** The clip (a second long) from the pose at {@code round} (whole numbers are full rounds) to its staring twin. */
    static String between(String pose, double round) {
        return pose + "~" + Math.floorMod(Math.round(round * MOMENTS), MOMENTS);
    }

    private BakedGeoModel model(String name) {
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(AntMesh.geo(name));
        if (model != null) {
            madeOf.put(name, model);
        }
        return model;
    }

    private boolean make(Size size, String name, Map<Size, AntMesh> into) {
        BakedGeoModel model = model(name);
        var clips = GeckoLibCache.getBakedAnimations().get(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "animations/entity/" + size.model + ".animation.json"));
        Animation walk = clips == null ? null : clips.getAnimation("walk"), idle = clips == null ? null : clips.getAnimation("idle");
        if (model == null || walk == null && size != Size.GRUB) {
            return false;                       // GeckoLib has not read them yet
        }
        Map<String, AntMesh.Frames> poses = new LinkedHashMap<>();
        CurtainPlan.current().poses.getOrDefault(size, Map.of()).forEach((pose, p) -> poses.put(pose, AntMesh.of(p)));
        for (String pose : List.copyOf(poses.keySet())) {
            for (int m = 0; m < MOMENTS && size == Size.SOLDIER && stares(size, pose); m++) {
                var own = CurtainPlan.current().poses.get(size);
                poses.put(between(pose, m / (double) MOMENTS), AntMesh.between(own.get(pose), m / (float) MOMENTS, own.get(pose + CurtainPlan.STARE), 7));
            }
        }
        poses.put(WALK, walk == null ? STILL : AntMesh.of(walk, WALK_FRAMES));
        poses.put(STAND, idle == null ? STILL : AntMesh.of(idle));
        // with the queen: a small one feeds her, a medium one feels her over, a soldier stands guard
        Animation tend = clips == null ? null : clips.getAnimation(size == Size.SMALL ? "feed" : size == Size.MEDIUM ? "greet" : "guard_hold");
        poses.put(TEND, tend == null ? poses.get(STAND) : AntMesh.of(tend));
        into.put(size, new AntMesh(model, name, size.scale, poses, shaders));
        return false;
    }

    AntMesh ant(Size size, boolean farOff) {
        AntMesh mesh = farOff ? far.get(size) : null;
        return mesh != null ? mesh : near.get(size);
    }

    AntMesh brood(String name) {
        return brood.get(name);
    }

    void close() {
        near.values().forEach(AntMesh::close);
        far.values().forEach(AntMesh::close);
        brood.values().forEach(AntMesh::close);
        near.clear();
        far.clear();
        brood.clear();
        madeOf.clear();
        failed = false;
    }
}
