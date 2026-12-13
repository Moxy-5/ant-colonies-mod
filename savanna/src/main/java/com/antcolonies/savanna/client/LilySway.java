package com.antcolonies.savanna.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;


import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.PlantPush;
import com.antcolonies.savanna.block.SwayingPlant;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.lily.LilyShape;
import com.antcolonies.savanna.client.dust.DustDevils;
import com.antcolonies.savanna.weather.DustDevilEntity;
import com.antcolonies.savanna.weather.TumbleweedEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * The plants that sway ({@link SwayingPlant}): the savanna lilies and woodland flowers when pushed (Neon's card part 3A, {@code docs/handoff/savanna_lilies.md};
 * the user, 2026-12-07, "Yes, build them"), springing back after a player or a big animal has gone through them, and since 2026-12-13
 * ({@code docs/plans/drylands-wind.md}, part 5) our grass too, in a dust devil's wind ({@link PlantWind}, which bends the flowers as well) and under a
 * tumbleweed rolling through it. The river lily is soft and whippy (up to {@link #RIVER_MOST} over, swinging three or four times as it settles in
 * about two seconds), the woody impala lily stiff (up to {@link #IMPALA_MOST}, a short shudder settling in about a second
 * and a quarter), a tuft of grass slow and loose, laid almost flat by a dust devil's middle ({@link #GRASS_FLAT}); a push puffs a little pollen from a river lily
 * in flower and shakes petals from an impala lily in flower.
 * <b>The land's own gusts move no plant for now</b> (the user, 2026-12-08: "thats what shaders are for and its just unnecessary gpu load",
 * {@code docs/plans/woodland-color.md}, step 4; and 2026-12-13: no rule against it, only not now): a plant nothing touches stands still in its
 * chunk's mesh, costing nothing. They would be one more of {@link #winds}.
 *
 * <p>How it is drawn: a plant is a block, drawn once into its chunk's mesh, and a block model cannot move. So a plant that is
 * pushed or blown on goes "live": its chunk mesh leaves it out (its model's {@link Model}, asked by the chunk builder, hides it)
 * and this draws it every frame, its own model as the chunk draws it (recorded once, {@link Mesh}) bent from its foot the
 * way the reeds bend ({@link PlantPushClient.Bend}: a point moves by the lean times the square of its share of the plant's
 * height). Once nothing moves it and its spring has settled it goes back into its chunk's mesh (drawn here
 * {@link #GRACE} ticks longer while the chunk is built again). Going live and back each rebuild its chunk section, so a
 * wind's plants are looked for, and all plants put back, only every {@link #LOOK} ticks, many to one rebuild: those a wind is about to reach go
 * live upright, before it bends them. A live plant out of the camera's sight is not drawn; at most {@link #MOST_LIVE} flowers and {@link #MOST_GRASS} tufts are live at once.
 *
 * <p>Who pushes is the reeds' rule ({@link PlantPush#pusher}: a player or an animal at least 0.6 wide), within
 * {@link #REACH} blocks of the camera; grass only a tumbleweed pushes. A box over a plant's root or one of its guards leans it, a still body straight
 * away from its middle, a moving one forward and out of its way (never back while pushed), the more the deeper the box
 * goes into its leaves (fully when it reaches the plant's middle; {@link SwayingPlant#swaySpread}): a buffalo walking over a river
 * lily lays it right over, one brushing past an impala lily's trunk leans it most of its way, an impala passing a block
 * off only stirs its leaf tips. The spring is the reeds' ({@link PlantPushClient.Sway}) with each plant's own pull and
 * damping.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class LilySway {
    /** How near the camera a body must be for its pushes to be drawn (blocks; my pick). */
    static final double REACH = 32;
    /** The most flowers live at once (a herd through a field: the first pushed come first). */
    static final int MOST_LIVE = 48;
    /** The most tufts live at once: more than two dust devils' rings hold in the thickest grass (about 240 each); a tuft is 8 faces where a lily is hundreds. */
    static final int MOST_GRASS = 500;
    /** The river lily's spring (per tick): swings about 3.6 times, under a twentieth in 44 ticks (2.2 s; Neon's feel). */
    static final float RIVER_PULL = 0.25F, RIVER_DAMP = 0.13F;
    /** The impala lily's: stiffer, quicker, under a twentieth in about 26 ticks (1.3 s). */
    static final float IMPALA_PULL = 0.35F, IMPALA_DAMP = 0.21F;
    /**
     * How far over a push leans each at most (radians: 20 and 8.6 degrees). The spring carries a lily a little past a
     * quick push (an animal walking through, its push built up in about 5 ticks), so it peaks near 30 and 12 degrees,
     * inside Neon's 22 to 30 and 8 to 14 ({@code LilySpringTest}); the first picks, 29 and 12, peaked at 43 and 17.
     */
    static final float RIVER_MOST = 0.35F, IMPALA_MOST = 0.15F;
    /** A tuft's spring, by the wind page ({@code neon_wind_effects.html}: pull 24 and damping 4.8 a second): one slow swing past upright. */
    static final float GRASS_PULL = 0.06F, GRASS_DAMP = 0.24F;
    /** How far over a tumbleweed lays a tuft, how far a full gust does, and the furthest it ever leans (radians: 34, 55 and 64 degrees; the last two the page's). */
    static final float GRASS_PUSH = 0.6F, GRASS_BLOWN = 0.96F, GRASS_FLAT = 1.12F;
    /** A flower in a full gust leans as far as a push leans it, and at most this much further in the middle of a dust devil (30 and 13 degrees: inside Neon's ranges for them). */
    static final float FLOWER_FLAT = 1.5F;
    /** Every so many ticks the plants round a wind are looked for, so far ahead of it (blocks), and settled plants put back. */
    static final int LOOK = 10;
    static final double AHEAD = 1.5;
    /** Plants so much higher or lower than a wind's foot do not feel it (blocks), and so near the camera a plant bends in full, at {@link #REACH} not at all. */
    private static final double HIGH = 4, FULL = 26;
    /** Ticks a plant is still drawn here after its chunk has it again, ticks between recordings. */
    static final int GRACE = 20, RECORD_AGAIN = 100;
    /** Ticks between two puffs of one plant. */
    static final int PUFF_AGAIN = 30;

    /** The plants the chunk builder leaves out (drawn here; thread safe: it builds off the main thread). */
    static final Set<Long> HIDDEN = ConcurrentHashMap.newKeySet();
    /** The live plants, by root block. */
    private static final Map<Long, Plant> LIVE = new HashMap<>();
    private static int liveGrass;
    private static ClientLevel liveIn;
    private static long ticks;

    private static final ModelProperty<Boolean> HIDE = new ModelProperty<>();

    /** One live plant. */
    static final class Plant {
        final BlockPos pos;
        final SwayingPlant.Feel feel;
        /** Where its foot stands (its block's middle, with its random offset), whether it is two blocks, and whether the sky is over it: only then any wind reaches it. */
        double x, z;
        boolean two, open;
        final PlantPushClient.Sway spring = new PlantPushClient.Sway(true);
        /** Pushed this tick; pushed by a body on the move this tick, and the tick before. */
        boolean pushed, touched, touchedBefore;
        /** Live till this tick at least: a wind is near. */
        long near = -1;
        /** The tick it went back into its chunk's mesh (-1 while it is out of it). */
        long backAt = -1;
        int puffWait;
        Mesh mesh;
        private BlockState spreadOf;
        private double spread = 0.5;      // (its leaves' reach, read again when its state changes)

        Plant(BlockPos pos, SwayingPlant.Feel feel) {
            this.pos = pos;
            this.feel = feel;
            x = pos.getX() + 0.5;
            z = pos.getZ() + 0.5;
        }

        boolean grass() {
            return feel == SwayingPlant.Feel.GRASS;
        }

        boolean soft() {
            return feel == SwayingPlant.Feel.SOFT;
        }

        /** How far its leaves reach out from its root block's middle (blocks). */
        double spread(ClientLevel level) {
            BlockState state = level.getBlockState(pos);
            if (state != spreadOf && state.getBlock() instanceof SwayingPlant plant) {
                spread = plant.swaySpread(state);
                spreadOf = state;
            }
            return spread;
        }

        float pull() {
            return grass() ? GRASS_PULL : soft() ? RIVER_PULL : IMPALA_PULL;
        }

        float damp() {
            return grass() ? GRASS_DAMP : soft() ? RIVER_DAMP : IMPALA_DAMP;
        }

        /** The furthest a push leans it. */
        float most() {
            return grass() ? GRASS_PUSH : soft() ? RIVER_MOST : IMPALA_MOST;
        }

        /** How far a full gust leans it, and the furthest anything does. */
        float blown() {
            return grass() ? GRASS_BLOWN : most();
        }

        float flat() {
            return grass() ? GRASS_FLAT : most() * FLOWER_FLAT;
        }

        /** Before a tick's pushes and winds. */
        void calm() {
            spring.wantX = 0;
            spring.wantZ = 0;
            pushed = false;
            touched = false;
        }

        /** After its pushes: what a wind adds, {@code share} of it (0 to 1). Returns whether it blows here at all. */
        boolean blow(PlantWind wind, double share) {
            double[] to = wind.bend(x, z);
            spring.wantX += (float) (to[0] * blown() * share);
            spring.wantZ += (float) (to[1] * blown() * share);
            return to[0] != 0 || to[1] != 0;
        }

        void step() {
            spring.step(pull(), damp());
            float len = Mth.sqrt(spring.x * spring.x + spring.z * spring.z);
            if (len > flat() && grass()) {
                spring.x *= flat() / len;                      // (the page's: it lies down no further, however the wind whips)
                spring.z *= flat() / len;
            }
        }

        /** The wanted lean no further than this. */
        void within(float most) {
            float len = Mth.sqrt(spring.wantX * spring.wantX + spring.wantZ * spring.wantZ);
            if (len > most) {
                spring.wantX *= most / len;
                spring.wantZ *= most / len;
            }
        }

        /** Whether it may go back into its chunk's mesh: nothing pushes it, no wind is near and its spring has settled. */
        boolean still(long now) {
            return !pushed && now > near && spring.settled();
        }
    }

    private LilySway() {
    }

    // ---------------------------------------------------------------- the chunk builder's side

    /** A swaying plant's model: as baked, but left out of its chunk while the plant is live. */
    static final class Model extends BakedModelWrapper<BakedModel> {
        Model(BakedModel baked) {
            super(baked);
        }

        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            data = super.getModelData(level, pos, state, data);
            return !HIDDEN.isEmpty() && HIDDEN.contains(pos.asLong()) ? data.derive().with(HIDE, true).build() : data;
        }

        @Override
        public List<net.minecraft.client.renderer.block.model.BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand,
                ModelData data, RenderType type) {
            return Boolean.TRUE.equals(data.get(HIDE)) ? List.of() : super.getQuads(state, side, rand, data, type);
        }

        @Override
        public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
            return Boolean.TRUE.equals(data.get(HIDE)) ? ChunkRenderTypeSet.none() : super.getRenderTypes(state, rand, data);
        }
    }

    @SubscribeEvent
    public static void onModelsBaked(ModelEvent.ModifyBakingResult event) {
        // every plant that sways: the two lilies, the woodland flowers and the lotus, and our grass
        for (Map.Entry<ModelResourceLocation, BakedModel> e : event.getModels().entrySet()) {
            ModelResourceLocation at = e.getKey();
            if (at.id().getNamespace().equals(SavannaMod.MODID) && !at.variant().equals("inventory")
                    && net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(at.id()) instanceof SwayingPlant plant && plant.sways()) {
                e.setValue(new Model(e.getValue()));
            }
        }
    }

    // ---------------------------------------------------------------- a tick

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != liveIn) {
            LIVE.clear();
            HIDDEN.clear();
            liveGrass = 0;
            liveIn = level;
        }
        if (level == null || mc.isPaused() || !level.tickRateManager().runsNormally()) {
            return;                                            // (frozen with the game, as the reeds)
        }
        ticks++;
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        LIVE.values().forEach(Plant::calm);
        for (Entity entity : level.entitiesForRendering()) {
            if (PlantPush.pusher(entity) && !(entity instanceof DustDevilEntity) && entity.distanceToSqr(cam) < REACH * REACH) {
                feel(mc, level, entity);
            }
        }
        if (ticks % LOOK == 0) {
            for (PlantWind wind : winds()) {
                reach(mc, level, wind, cam);
            }
        }
        for (Iterator<Map.Entry<Long, Plant>> it = LIVE.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Long, Plant> e = it.next();
            Plant plant = e.getValue();
            BlockState state = level.getBlockState(plant.pos);
            if (!(state.getBlock() instanceof SwayingPlant kind) || kind.feel() != plant.feel || SwayingPlant.two(state) != plant.two) {
                hide(plant, false);                            // gone, or another plant now
                redraw(mc, plant);
                liveGrass -= plant.grass() ? 1 : 0;
                it.remove();
                continue;
            }
            plant.within(plant.most());
            if (plant.open) {
                double share = 1 - Mth.clamp((Math.sqrt(Mth.square(plant.x - cam.x) + Mth.square(plant.z - cam.z)) - FULL) / (REACH - FULL), 0, 1);
                for (PlantWind wind : winds()) {
                    if (Math.abs(wind.windY() - plant.pos.getY()) <= HIGH && plant.blow(wind, share) && kind.strawy(state)) {
                        wind.mayTear(plant.x, plant.pos.getY() + kind.swayTop(state) * 0.7, plant.z);
                    }
                }
                plant.within(plant.flat());
            }
            plant.step();
            if (plant.touched && !plant.touchedBefore && plant.puffWait <= 0 && kind instanceof GrownLilyBlock grown) {
                puff(level, plant, state, grown);
                plant.puffWait = PUFF_AGAIN;
            }
            plant.touchedBefore = plant.touched;
            plant.puffWait--;
            boolean still = plant.still(ticks);
            if (!still && plant.backAt >= 0) {
                hide(plant, true);                             // moved again before it was let go
                redraw(mc, plant);
                plant.backAt = -1;
            } else if (still && plant.backAt < 0 && ticks % LOOK == 0) {
                hide(plant, false);                            // back into its chunk, drawn here a little longer
                redraw(mc, plant);
                plant.backAt = ticks;
            } else if (still && plant.backAt >= 0 && ticks - plant.backAt > GRACE) {
                liveGrass -= plant.grass() ? 1 : 0;
                it.remove();
            }
        }
    }

    /** What blows over the plants today: the dust devils. (The land's own gusts would keep every plant in sight live: measure that first.) */
    private static Iterable<? extends PlantWind> winds() {
        return DustDevils.winds();
    }

    /** The plants under the open sky that a wind reaches, or will before the next look, go live and are kept so till then. */
    private static void reach(Minecraft mc, ClientLevel level, PlantWind wind, Vec3 cam) {
        double within = wind.bendsWithin() + AHEAD;
        if (within <= AHEAD || Mth.square(wind.windX() - cam.x) + Mth.square(wind.windZ() - cam.z) > Mth.square(REACH + within)) {
            return;
        }
        for (int x = Mth.floor(wind.windX() - within); x <= Mth.floor(wind.windX() + within); x++) {
            for (int z = Mth.floor(wind.windZ() - within); z <= Mth.floor(wind.windZ() + within); z++) {
                if (Mth.square(x + 0.5 - wind.windX()) + Mth.square(z + 0.5 - wind.windZ()) > within * within
                        || Mth.square(x + 0.5 - cam.x) + Mth.square(z + 0.5 - cam.z) > REACH * REACH) {
                    continue;
                }
                BlockPos at = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, new BlockPos(x, 0, z)).below();
                BlockPos foot = Math.abs(at.getY() - wind.windY()) > HIGH + 2 ? null : SwayingPlant.foot(at, level.getBlockState(at));
                Plant plant = foot == null ? null : wake(mc, level, foot);
                if (plant != null) {
                    plant.near = ticks + LOOK;
                }
            }
        }
    }

    /** Its chunk leaves it out from the next time it is built, or has it again. */
    private static void hide(Plant plant, boolean hidden) {
        for (int up = 0; up < (plant.two ? 2 : 1); up++) {
            long at = plant.pos.above(up).asLong();
            if (hidden) {
                HIDDEN.add(at);
            } else {
                HIDDEN.remove(at);
            }
        }
    }

    /** Sections built again by going live and back since the last cost line (measured with {@code -PlilyCost}). */
    private static long redraws;

    /** Its chunk section built again (it hides or shows the plant). */
    private static void redraw(Minecraft mc, Plant plant) {
        for (int up = 0; up < (plant.two ? 2 : 1); up++) {
            redraws++;
            mc.levelRenderer.setSectionDirty(net.minecraft.core.SectionPos.blockToSectionCoord(plant.pos.getX()),
                    net.minecraft.core.SectionPos.blockToSectionCoord(plant.pos.getY() + up), net.minecraft.core.SectionPos.blockToSectionCoord(plant.pos.getZ()));
        }
    }

    /** The live plant at root, made live now if it is a swaying plant and there is room; null when it cannot be. */
    private static Plant wake(Minecraft mc, ClientLevel level, BlockPos root) {
        long at = root.asLong();
        Plant plant = LIVE.get(at);
        if (plant != null) {
            return plant;
        }
        BlockState state = level.getBlockState(root);
        if (!(state.getBlock() instanceof SwayingPlant kind) || !kind.sways()) {
            return null;
        }
        boolean grass = kind.feel() == SwayingPlant.Feel.GRASS, two = SwayingPlant.two(state);
        if (grass ? liveGrass >= MOST_GRASS : LIVE.size() - liveGrass >= MOST_LIVE) {
            return null;
        }
        if (two && level.getBlockState(root.above()).getBlock() != state.getBlock()) {
            return null;                                       // (half a tall tuft, as a command leaves it)
        }
        plant = new Plant(root.immutable(), kind.feel());
        Vec3 off = state.getOffset(level, root);
        plant.x += off.x;
        plant.z += off.z;
        plant.two = two;
        plant.open = level.getHeight(Heightmap.Types.WORLD_SURFACE, root.getX(), root.getZ()) <= root.getY() + Mth.ceil(kind.swayTop(state)) + 1;
        LIVE.put(at, plant);
        liveGrass += grass ? 1 : 0;
        hide(plant, true);
        redraw(mc, plant);
        return plant;
    }

    /**
     * What {@code entity} does to the plants under its boxes: each plant whose root or guard block a box overlaps goes
     * live ({@link #wake}) and leans, the deeper the box is in its leaves the more; a still body leans it straight away
     * from its middle, a moving one forward and out of its way (the reeds' rule, away from the middle and a little along
     * the way, flipped a lily from forward to back in one tick as a body's middle passed it, and the whippy spring then
     * swung it 70 degrees, flat on the ground: the first film, 2026-12-07).
     */
    private static void feel(Minecraft mc, ClientLevel level, Entity entity) {
        double mx = entity.getX() - entity.xo, mz = entity.getZ() - entity.zo, ml = Math.sqrt(mx * mx + mz * mz);
        boolean moving = ml > 0.03;
        if (ml > 1.0E-3) {
            mx /= ml;
            mz /= ml;
        } else {
            mx = 0;
            mz = 0;
        }
        boolean tumbleweed = entity instanceof TumbleweedEntity;
        if (tumbleweed && (ticks + entity.getId()) % LOOK == 0) { // the tufts it will roll over next go live in one go
            PlantPush.eachBlock(entity.getBoundingBox().expandTowards((entity.getX() - entity.xo) * LOOK, 0, (entity.getZ() - entity.zo) * LOOK), at -> {
                BlockPos root = SwayingPlant.foot(at, level.getBlockState(at));
                Plant plant = root == null ? null : wake(mc, level, root);
                if (plant != null) {
                    plant.near = ticks + LOOK;
                }
            });
        }
        Map<Long, double[]> pushes = new HashMap<>();             // root -> {lean x, lean z, closeness}
        Map<Long, Plant> who = new HashMap<>();
        for (AABB box : PlantPush.body(entity)) {
            double wantX = mx, wantZ = mz;
            PlantPush.eachBlock(box, at -> {
                BlockState state = level.getBlockState(at);
                BlockPos root = SwayingPlant.foot(at, state);
                if (root == null || !tumbleweed && state.getBlock() instanceof SwayingPlant kind && kind.feel() == SwayingPlant.Feel.GRASS) {
                    return;
                }
                Plant plant = wake(mc, level, root);
                if (plant == null) {
                    return;
                }
                double[] to = push(box, wantX, wantZ, plant.x, plant.z, plant.spread(level)), had = pushes.get(root.asLong());
                if (had != null && had[2] >= to[2]) {
                    return;
                }
                pushes.put(root.asLong(), to);
                who.put(root.asLong(), plant);
                plant.pushed = true;
                if (moving) {
                    plant.touched = true;
                }
            });
        }
        pushes.forEach((root, p) -> {
            Plant plant = who.get(root);
            plant.spring.wantX += (float) (p[0] * plant.most() * p[2]);
            plant.spring.wantZ += (float) (p[1] * plant.most() * p[2]);
        });
    }

    /**
     * How a body's box going {@code wayX}, {@code wayZ} (one long, or nothing for one that stands) leans a plant at px, pz whose leaves reach {@code spread} out: toward x
     * and z, and how much of its most, 0 to 1.
     */
    static double[] push(AABB box, double wayX, double wayZ, double px, double pz, double spread) {
        Vec3 mid = box.getCenter();
        double dx = px - mid.x, dz = pz - mid.z, half = box.getXsize() / 2;
        double close = Mth.clamp((spread + half - Math.sqrt(dx * dx + dz * dz)) / spread, 0, 1);   // how deep into its leaves
        if (wayX != 0 || wayZ != 0) {
            // a body on the move pushes a lily forward and out of its way, never back: the part of the lily's way
            // from its middle across the body's way, and forward its half width (straight on along its middle
            // line, at 45 degrees from its flank); back only by the spring once it has gone
            double along = dx * wayX + dz * wayZ;
            dx += (half - along) * wayX;
            dz += (half - along) * wayZ;
        }
        double wl = Math.sqrt(dx * dx + dz * dz);
        return wl >= 1.0E-3 ? new double[] {dx / wl, dz / wl, close} : new double[3];
    }

    /**
     * A push's puff: one or two motes from a soft plant's open flowers, two or three from a stiff one's, each what the plant
     * shakes off ({@link GrownLilyBlock#puff}: the river lily's pollen and scarlet, the impala lily's petals).
     */
    private static void puff(ClientLevel level, Plant plant, BlockState state, GrownLilyBlock grown) {
        List<LilyShape.Perch> flowers = grown.shapeOf(state).perches(grown.stageName(state), GrownLilyBlock.quarters(state));
        if (flowers.isEmpty()) {
            return;
        }
        RandomSource random = level.random;
        int n = plant.soft() ? 1 + random.nextInt(2) : 2 + random.nextInt(2);
        for (int i = 0; i < n; i++) {
            Vec3 f = flowers.get(random.nextInt(flowers.size())).flower();
            double x = plant.pos.getX() + f.x, y = plant.pos.getY() + f.y, z = plant.pos.getZ() + f.z;
            level.addParticle(grown.puff(i), x, y, z, 0, plant.soft() ? 0.01 : 0, 0);     // (motes drift up, petals fall)
        }
    }

    // ---------------------------------------------------------------- a frame

    private static final boolean COST = Boolean.getBoolean("antcolonies.lilyCost");
    private static long costNanos, costFrames, costLive, costDrawn;

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || event.getPoseStack() == null) {
            return;
        }
        if (COST) {
            costLine();
        }
        if (LIVE.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || level != liveIn) {
            return;
        }
        long start = COST ? System.nanoTime() : 0;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        List<RenderType> used = new ArrayList<>(2);
        boolean recording = false;
        net.minecraft.client.renderer.culling.Frustum frustum = event.getFrustum();
        int drawn = 0;
        for (Plant plant : LIVE.values()) {
            BlockPos pos = plant.pos;
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof SwayingPlant kind)) {
                continue;
            }
            if (frustum != null && !frustum.isVisible(new AABB(pos).inflate(plant.two ? 2.0 : 1.0, 0.0, plant.two ? 2.0 : 1.0).expandTowards(0.0, 1.0, 0.0))) {
                continue;                                      // out of sight (its leaves within a block round, as tall as two)
            }
            drawn++;
            if (plant.mesh == null || plant.mesh.state != state || ticks - plant.mesh.at > RECORD_AGAIN) {
                if (!recording) {
                    ModelBlockRenderer.enableCaching();        // (the chunk builder's light cache, for the recording)
                    recording = true;
                }
                plant.mesh = Mesh.record(mc, level, pos, state, plant);
            }
            PlantPushClient.Sway s = plant.spring;
            float leanX = Mth.lerp(partial, s.oldX, s.x), leanZ = Mth.lerp(partial, s.oldZ, s.z);
            float ox = (float) (pos.getX() - cam.x), oy = (float) (pos.getY() - cam.y), oz = (float) (pos.getZ() - cam.z);
            for (Mesh.Part part : plant.mesh.parts) {
                VertexConsumer out = buffers.getBuffer(part.type);
                if (!used.contains(part.type)) {
                    used.add(part.type);
                }
                part.replay(new PlantPushClient.Bend(out, ox + 0.5F, oy, oz + 0.5F, (float) kind.swayTop(state), leanX, leanZ, 0, 0), ox, oy, oz);
            }
        }
        if (recording) {
            ModelBlockRenderer.clearCache();
        }
        for (RenderType type : used) {
            buffers.endBatch(type);
        }
        if (COST) {
            costNanos += System.nanoTime() - start;
            costLive += LIVE.size();
            costDrawn += drawn;
        }
    }

    /** Every 600 frames with {@code -PlilyCost}: the live plants, the time drawing them and the sections rebuilt. */
    private static void costLine() {
        if (++costFrames == 600) {
            SavannaMod.LOGGER.info("[plant sway] {} live and {} in sight on average, {} ms a frame drawing them, {} chunk sections "
                    + "rebuilt by plants going live or back ({} frames)", String.format("%.1f", costLive / 600.0),
                    String.format("%.1f", costDrawn / 600.0), String.format("%.3f", costNanos / 600.0 / 1.0E6), redraws, costFrames);
            costNanos = costFrames = costLive = costDrawn = redraws = 0;
        }
    }

    /**
     * A plant's model as its chunk draws it (its corner shading and light from the world round it), recorded once in its
     * block's own coordinates, then given out each frame moved to the camera's.
     */
    static final class Mesh {
        final BlockState state;
        final long at;
        final List<Part> parts;

        private Mesh(BlockState state, long at, List<Part> parts) {
            this.state = state;
            this.at = at;
            this.parts = parts;
        }

        static Mesh record(Minecraft mc, ClientLevel level, BlockPos pos, BlockState state, Plant plant) {
            List<Part> parts = new ArrayList<>();
            for (int up = 0; up < (plant.two ? 2 : 1); up++) {
                BlockPos at = pos.above(up);
                BlockState block = up == 0 ? state : level.getBlockState(at);
                BakedModel model = mc.getBlockRenderer().getBlockModel(block);
                RandomSource random = RandomSource.create();
                long seed = block.getSeed(at);
                random.setSeed(seed);
                for (RenderType type : model.getRenderTypes(block, random, ModelData.EMPTY)) {
                    Part part = new Part(type, plant.grass() ? 32 : 256);
                    PoseStack pose = new PoseStack();
                    pose.translate(0, up, 0);
                    mc.getBlockRenderer().getModelRenderer().tesselateBlock(level, model, block, at, pose, part, true, random,
                            seed, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, type);
                    parts.add(plant.grass() ? part.halved() : part);
                }
            }
            // (not all the plants of one wind read their light again in the same frame)
            return new Mesh(state, ticks - (pos.getX() * 7 + pos.getZ() * 13 & 31), parts);
        }

        /** One render type's vertices: where (in its block), colour, picture place, overlay, light and normal. */
        static final class Part implements VertexConsumer {
            final RenderType type;
            private float[] xyzuv;
            private int[] col;                                  // colour, overlay, light, packed normal
            private int n;

            /** With room for so many vertices to begin with. */
            Part(RenderType type, int room) {
                this.type = type;
                xyzuv = new float[5 * room];
                col = new int[4 * room];
            }

            private void grow() {
                if ((n + 1) * 5 > xyzuv.length) {
                    xyzuv = java.util.Arrays.copyOf(xyzuv, xyzuv.length * 2);
                    col = java.util.Arrays.copyOf(col, col.length * 2);
                }
            }

            @Override
            public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
                grow();
                int f = n * 5, i = n * 4;
                xyzuv[f] = x;
                xyzuv[f + 1] = y;
                xyzuv[f + 2] = z;
                xyzuv[f + 3] = u;
                xyzuv[f + 4] = v;
                col[i] = color;
                col[i + 1] = overlay;
                col[i + 2] = light;
                col[i + 3] = pack(nx, ny, nz);
                n++;
            }

            @Override
            public VertexConsumer addVertex(float x, float y, float z) {
                addVertex(x, y, z, -1, 0, 0, OverlayTexture.NO_OVERLAY, 0, 0, 1, 0);
                return this;
            }

            @Override
            public VertexConsumer setColor(int red, int green, int blue, int alpha) {
                col[(n - 1) * 4] = (alpha & 255) << 24 | (red & 255) << 16 | (green & 255) << 8 | blue & 255;
                return this;
            }

            @Override
            public VertexConsumer setUv(float u, float v) {
                xyzuv[(n - 1) * 5 + 3] = u;
                xyzuv[(n - 1) * 5 + 4] = v;
                return this;
            }

            @Override
            public VertexConsumer setUv1(int u, int v) {
                col[(n - 1) * 4 + 1] = u & 65535 | (v & 65535) << 16;
                return this;
            }

            @Override
            public VertexConsumer setUv2(int u, int v) {
                col[(n - 1) * 4 + 2] = u & 65535 | (v & 65535) << 16;
                return this;
            }

            @Override
            public VertexConsumer setNormal(float x, float y, float z) {
                col[(n - 1) * 4 + 3] = pack(x, y, z);
                return this;
            }

            private static int pack(float x, float y, float z) {
                return (Math.round(Mth.clamp(x, -1, 1) * 127) & 255) | (Math.round(Mth.clamp(y, -1, 1) * 127) & 255) << 8
                        | (Math.round(Mth.clamp(z, -1, 1) * 127) & 255) << 16;
            }

            private static float unpack(int packed, int shift) {
                return (byte) (packed >> shift) / 127F;
            }

            /**
             * Its faces each cut in two halfway up: a tuft's face is one piece from foot to tip, which a bend only tips over; cut, it bows, as on the wind page. (A
             * tuft's model is lit flat, so a cut's corners take the colour and light of the face's first.)
             */
            Part halved() {
                Part out = new Part(type, n * 2);
                float[][] c = new float[4][];
                for (int k = 0; k + 3 < n; k += 4) {
                    for (int i = 0; i < 4; i++) {
                        c[i] = java.util.Arrays.copyOfRange(xyzuv, (k + i) * 5, (k + i + 1) * 5);
                    }
                    // the two sides that climb: from its first corner to its second and its fourth to its third, or the other two
                    boolean first = Math.abs(c[0][1] - c[1][1]) >= Math.abs(c[1][1] - c[2][1]);
                    float[] a = between(first ? c[0] : c[1], first ? c[1] : c[2]), b = between(first ? c[3] : c[0], first ? c[2] : c[3]);
                    float[][] cut = first ? new float[][] {c[0], a, b, c[3], a, c[1], c[2], b} : new float[][] {c[0], c[1], a, b, b, a, c[2], c[3]};
                    for (float[] at : cut) {
                        out.grow();
                        System.arraycopy(at, 0, out.xyzuv, out.n * 5, 5);
                        System.arraycopy(col, k * 4, out.col, out.n * 4, 4);
                        out.n++;
                    }
                }
                return out;
            }

            private static float[] between(float[] a, float[] b) {
                float[] mid = new float[5];
                for (int i = 0; i < 5; i++) {
                    mid[i] = (a[i] + b[i]) / 2;
                }
                return mid;
            }

            /** Every vertex into {@code out}, moved by (ox, oy, oz) from its block's coordinates. */
            void replay(VertexConsumer out, float ox, float oy, float oz) {
                for (int k = 0; k < n; k++) {
                    int f = k * 5, i = k * 4, nrm = col[i + 3];
                    out.addVertex(ox + xyzuv[f], oy + xyzuv[f + 1], oz + xyzuv[f + 2], col[i], xyzuv[f + 3], xyzuv[f + 4], col[i + 1],
                            col[i + 2], unpack(nrm, 0), unpack(nrm, 8), unpack(nrm, 16));
                }
            }
        }
    }
}
