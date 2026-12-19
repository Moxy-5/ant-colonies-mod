package com.antcolonies.savanna.client;

import java.util.EnumMap;
import java.util.Map;

import com.antcolonies.savanna.client.dust.FallsAir;
import com.antcolonies.savanna.client.dust.FallsAir.Foot;
import com.antcolonies.savanna.client.dust.FallsAir.Part;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * One piece of a fall's foot ({@link Part}), let go by {@code client/dust/FallsAir} and moved, sized and faded as Neon's page moves it
 * ({@code references/rocky_steppe/rocky_steppe_river_studio.html} on {@code neon/studio}, {@code buildCascadeFX}; its seconds are 20 ticks here, its "+z" the
 * way the water leaps): the foam bursts up and out, slows and settles back swelling; the mist rises behind it; drops hop out as little cubes; froth and rings
 * lie flat on the pool; the lip's froth lies on the water as it curls over; a streak runs down the falling water's face. At a greater fall
 * ({@link Foot#power}) all of it leaps further and is bigger. Where a place of the page is a hash of the fall and the puff, it is a roll of the dice here.
 */
public class FallParticle extends TextureSheetParticle {
    private static final Map<Part, SpriteSet> SPRITES = new EnumMap<>(Part.class);

    private final Part part;
    private final SpriteSet sprites;
    /** The middle of the foot on the water; the way the water leaps, and across it. */
    private final double baseX, baseY, baseZ, wayX, wayZ, sideX, sideZ;
    private final float power, edge, top;
    private final float[] dice = new float[7];
    /** How far it has got, now and a tick ago (the flat and the solid ones are drawn from it). */
    private float life, lifeBefore, half, halfBefore;

    private FallParticle(ClientLevel level, Part part, Foot foot, int life, double wayX, double wayZ, SpriteSet sprites) {
        super(level, foot.x() + 0.5, foot.low(), foot.z() + 0.5);
        this.part = part;
        this.sprites = sprites;
        baseX = x;
        baseY = y;
        baseZ = z;
        this.wayX = wayX;
        this.wayZ = wayZ;
        sideX = -wayZ;
        sideZ = wayX;
        power = (float) foot.power();
        edge = (float) foot.edge();
        top = foot.drop();
        for (int i = 0; i < dice.length; i++) {
            dice[i] = random.nextFloat();
        }
        gravity = 0;
        hasPhysics = false;
        xd = yd = zd = 0;
        lifetime = life;
        setSize(1.5F, 1.5F);
        float shade = part == Part.FOAM ? Math.min(1, 0.95F + dice[6] * 0.07F) : 1;
        rCol = gCol = bCol = shade;
        if (part == Part.DROP) {
            setSprite(sprites.get(dice[4] > 0.48F ? 0 : 1, 1));
        } else if (part == Part.RING || part == Part.LIP || part == Part.STREAK) {
            pickSprite(sprites);
        }
        move(0);
        lifeBefore = this.life;
        halfBefore = half;
        xo = x;
        yo = y;
        zo = z;
    }

    /**
     * A piece of this foot, or none where it has no place: a lip only where the water is known to come over rock, a streak only on a side of the
     * falling water that stands open.
     */
    public static Particle make(ClientLevel level, Part part, Foot foot, int life) {
        SpriteSet sprites = SPRITES.get(part);
        if (sprites == null) {
            return null;
        }
        double wayX = foot.wayX(), wayZ = foot.wayZ(), far = Math.sqrt(wayX * wayX + wayZ * wayZ);
        if (part == Part.STREAK) {
            Direction open = open(level, foot);
            if (open == null) {
                return null;
            }
            wayX = open.getStepX();
            wayZ = open.getStepZ();
        } else if (far > 0) {
            wayX /= far;
            wayZ /= far;
        } else if (part == Part.LIP) {
            return null;
        } else { // (falling free: it splashes out all round)
            double turn = level.random.nextDouble() * Math.PI * 2;
            wayX = Math.cos(turn);
            wayZ = Math.sin(turn);
        }
        return new FallParticle(level, part, foot, life, wayX, wayZ, sprites);
    }

    /** A side of the falling water with air before it half way up: the way it leaps first. */
    private static Direction open(ClientLevel level, Foot foot) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int y = Mth.floor(foot.low() + 0.5) + foot.drop() / 2, from = level.random.nextInt(4);
        Direction found = null;
        for (int i = 0; i < 4; i++) {
            Direction d = Direction.from2DDataValue(from + i & 3);
            BlockState there = level.getBlockState(at.set(foot.x() + d.getStepX(), y, foot.z() + d.getStepZ()));
            if (!there.isAir()) {
                continue;
            }
            if (d.getStepX() * foot.wayX() + d.getStepZ() * foot.wayZ() > 0) {
                return d;
            }
            found = d;
        }
        return found;
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        lifeBefore = life;
        halfBefore = half;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        move((float) age / lifetime);
    }

    private static float smooth(float from, float to, float x) {
        float t = Mth.clamp((x - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Sets it {@code along} the way the water leaps and {@code aside}, {@code up} over the pool. */
    private void at(double along, double aside, double up) {
        setPos(baseX + wayX * along + sideX * aside, baseY + up, baseZ + wayZ * along + sideZ * aside);
    }

    private void move(float life) {
        this.life = life;
        float seconds = life * lifetime / 20F;
        switch (part) {
            case FOAM -> { // (it snaps out of the foot, the air slows it, it settles into a rolling bank)
                double slowed = (1 - Math.exp(-2.9 * seconds)) / 2.9;
                double up = (1.35 + dice[1] * 0.95) * edge * power, out = (1.65 + dice[2] * 1.15) * power;
                at(0.38 + (dice[4] - 0.5) * 0.24 + out * slowed + seconds * 0.28, (dice[3] - 0.5) * 0.96 + (dice[0] - 0.5) * 0.85 * slowed,
                        Math.max(0.06, 0.04 + up * slowed - 0.5 * 1.65 * power * seconds * seconds * 0.45));
                float swell = 0.52F + Mth.sin(Math.min(1, life * 1.35F) * Mth.PI * 0.65F) * 0.48F;
                half = swell * (0.76F + dice[5] * 0.36F) * (0.82F + edge * 0.28F) * (0.86F + power * 0.14F) * (float) Math.pow(power, 0.6) / 2;
                alpha = smooth(0, 0.10F, life) * (1 - smooth(0.72F, 1, life)) * 0.98F;
                setSprite(sprites.get(Math.min(5, (int) (life * 6)), 5));
            }
            case SPRAY -> {
                at(0.48 + life * 0.85 * power, (dice[0] - 0.5) * 0.95 + Mth.sin(seconds * 0.65F + dice[1] * Mth.TWO_PI) * 0.32, 0.25 + life * 1.35 * power * power);
                half = (0.78F + life * 0.85F) * (0.82F + edge * 0.26F) * (float) Math.pow(power, 0.8) / 2;
                alpha = Math.min(0.72F, Mth.sin(life * Mth.PI) * 0.62F);
                setSprite(sprites.get(Math.min(3, (int) (life * 4)), 3));
            }
            case DROP -> { // (a hop out and down again)
                float turn = (dice[0] - 0.5F) * 2.2F, out = (0.42F + dice[1] * 0.85F) * power, peak = (0.42F + dice[3] * 0.52F) * edge * power;
                at(0.40 + Mth.cos(turn) * out * life + life * 0.35, Mth.sin(turn) * out * life + (dice[2] - 0.5) * 0.72, 0.06 + 4 * peak * life * (1 - life));
                half = (dice[4] > 0.48F ? 0.048F : 0.058F) * (1 - life * 0.32F);
                alpha = Mth.sin(life * Mth.PI) * 0.95F;
            }
            case FROTH -> {
                at(0.45 + life * 2.65 * power, (dice[0] - 0.5) * 0.70 + Mth.sin(seconds * 0.85F + dice[1] * Mth.TWO_PI) * 0.22, 0.035);
                half = (0.44F + life * 0.42F) * (0.82F + edge * 0.28F);
                alpha = onWater() ? smooth(0, 0.14F, life) * (1 - smooth(0.65F, 1, life)) * 0.86F : 0;
                setSprite(sprites.get(Math.min(3, (int) (life * 4)), 3));
            }
            case RING -> {
                at(0.62 + life * 0.70, (dice[0] - 0.5) * 0.3, 0.025);
                half = (0.30F + life * 0.95F) * (0.85F + edge * 0.25F);
                alpha = onWater() ? Math.min(0.78F, Mth.sin(life * Mth.PI) * 0.62F) : 0;
            }
            case LIP -> { // (on the water as it comes over, just before the brink)
                at(-0.68, 0, top + 0.94);
                half = 0.52F;
                alpha = (0.55F - 0.45F * Mth.cos(life * Mth.TWO_PI)) * 0.58F * edge;
            }
            case STREAK -> { // (down the face of the falling water)
                at(0.505, 0, 0.5 + (top - 1) * (1 - life));
                half = 0.5F;
                alpha = smooth(0, 0.12F, life) * (1 - smooth(0.85F, 1, life)) * 0.9F;
            }
        }
        quadSize = half;
    }

    /** Open water's top lies under it. */
    private boolean onWater() {
        BlockPos here = BlockPos.containing(x, y - 0.1, z);
        return level.getFluidState(here).isSource() && level.getBlockState(here.above()).isAir();
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        if (part == Part.FOAM || part == Part.SPRAY) {
            super.render(buffer, camera, partialTicks);
            return;
        }
        Vec3 c = camera.getPosition();
        float px = (float) (Mth.lerp(partialTicks, xo, x) - c.x()), py = (float) (Mth.lerp(partialTicks, yo, y) - c.y()), pz = (float) (Mth.lerp(partialTicks, zo, z) - c.z());
        float h = Mth.lerp(partialTicks, halfBefore, half), wx = (float) wayX, wz = (float) wayZ, sx = (float) sideX, sz = (float) sideZ;
        int light = getLightColor(partialTicks);
        switch (part) {
            case DROP -> { // (a little cube, its top lit)
                quad(buffer, px, py + h, pz, 0, 0, h, h, 0, 0, 1, light);
                quad(buffer, px, py - h, pz, h, 0, 0, 0, 0, h, 0.6F, light);
                quad(buffer, px + h, py, pz, 0, h, 0, 0, 0, h, 0.82F, light);
                quad(buffer, px - h, py, pz, 0, 0, h, 0, h, 0, 0.82F, light);
                quad(buffer, px, py, pz + h, h, 0, 0, 0, h, 0, 0.7F, light);
                quad(buffer, px, py, pz - h, 0, h, 0, h, 0, 0, 0.7F, light);
            }
            case LIP -> { // (rising a little up the stream, as the water does)
                float along = 0.2F, rise = 0.03F;
                quad(buffer, px, py, pz, -wx * along, rise, -wz * along, sx * h, 0, sz * h, 1, light);
            }
            case STREAK -> { // (upright on the water's face, its light lines running down; mirrored for every other one)
                float turn = dice[0] < 0.5F ? h : -h;
                quad(buffer, px, py, pz, sx * turn, 0, sz * turn, 0, h, 0, 1, light);
                quad(buffer, px, py, pz, -sx * turn, 0, -sz * turn, 0, h, 0, 1, light);
            }
            default -> { // (flat on the water, seen from above; turned by quarters so no two lie alike)
                float flip = dice[2] < 0.5F ? h : -h;
                if (((int) (dice[2] * 4) & 1) == 1) {
                    quad(buffer, px, py, pz, flip, 0, 0, 0, 0, -flip, 1, light);
                } else {
                    quad(buffer, px, py, pz, 0, 0, flip, flip, 0, 0, 1, light);
                }
            }
        }
    }

    /** A card round a middle, out along {@code u} and {@code v} either way; it is seen from the side {@code u} cross {@code v} points to. */
    private void quad(VertexConsumer buffer, float cx, float cy, float cz, float ux, float uy, float uz, float vx, float vy, float vz, float shade, int light) {
        float r = rCol * shade, g = gCol * shade, b = bCol * shade;
        buffer.addVertex(cx - ux - vx, cy - uy - vy, cz - uz - vz).setUv(getU0(), getV1()).setColor(r, g, b, alpha).setLight(light);
        buffer.addVertex(cx + ux - vx, cy + uy - vy, cz + uz - vz).setUv(getU1(), getV1()).setColor(r, g, b, alpha).setLight(light);
        buffer.addVertex(cx + ux + vx, cy + uy + vy, cz + uz + vz).setUv(getU1(), getV0()).setColor(r, g, b, alpha).setLight(light);
        buffer.addVertex(cx - ux + vx, cy - uy + vy, cz - uz + vz).setUv(getU0(), getV0()).setColor(r, g, b, alpha).setLight(light);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    /**
     * Signs up a part's pictures. Its particles are made by {@link #make}; one asked for by the {@code /particle} command stands for a cascade's foot
     * there, the water leaping the way of its x and z speeds.
     */
    static ParticleProvider<SimpleParticleType> pictures(Part part, SpriteSet sprites) {
        SPRITES.put(part, sprites);
        return (type, level, x, y, z, xd, yd, zd) -> make(level, part,
                new FallsAir.Foot(Mth.floor(x), y, Mth.floor(z), 2, (int) Math.signum(xd), xd == 0 && zd == 0 ? 1 : (int) Math.signum(zd), true, true, 1), (part.least + part.most) / 2);
    }
}
