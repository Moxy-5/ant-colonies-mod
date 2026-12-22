package com.antcolonies.client;

import java.util.Comparator;
import java.util.List;
import java.util.WeakHashMap;

import com.antcolonies.ColonyFrameworkMod;
import com.antcolonies.entity.AntEggEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import com.mojang.math.Axis;
import net.minecraft.world.phys.AABB;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Draws an ant egg: a tiny pale grain, a box with smaller boxes on both ends. */
public class AntEggRenderer extends EntityRenderer<AntEggEntity> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(ColonyFrameworkMod.MODID, "ant_egg"), "main");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ColonyFrameworkMod.MODID, "textures/entity/ant_egg.png");

    private final ModelPart model;
    private final ModelPart shell;
    private final WeakHashMap<AntEggEntity, Offset> offsets = new WeakHashMap<>();
    private record Offset(long tick, double x, double z, EggClutch.Slot slot) {}

    public AntEggRenderer(EntityRendererProvider.Context context) {
        super(context);
        ModelPart root = context.bakeLayer(LAYER);
        this.model = root.getChild("egg");
        this.shell = root.getChild("shell");
        this.shadowRadius = 0.0F;
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("egg", CubeListBuilder.create()
                .texOffs(0, 8).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 1.0F, 2.0F)
                .texOffs(0, 0).addBox(-1.5F, 1.0F, -1.5F, 3.0F, 4.0F, 3.0F)
                .texOffs(8, 8).addBox(-1.0F, 5.0F, -1.0F, 2.0F, 1.0F, 2.0F), PartPose.ZERO);
        // Centred, lying on its side. Five steps along the long axis, 8 by 4 pixels.
        root.addOrReplaceChild("shell", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-2, -2, -2, 4, 4, 4)
                .texOffs(0, 8).addBox(-3.25F, -1.6F, -1.6F, 1.25F, 3.2F, 3.2F)
                .texOffs(0, 8).addBox(2, -1.6F, -1.6F, 1.25F, 3.2F, 3.2F)
                .texOffs(8, 8).addBox(-4, -1, -1, .75F, 2, 2)
                .texOffs(8, 8).addBox(3.25F, -1, -1, .75F, 2, 2), PartPose.ZERO);
        return LayerDefinition.create(mesh, 16, 16);
    }

    @Override
    public void render(AntEggEntity egg, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();

        VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        float length = egg.shellLength();
        if (length > 0) {
            Offset at = offset(egg);
            EggClutch.Slot slot = at.slot();
            pose.translate(at.x() - egg.getX() + slot.x() * length, slot.y() * length,
                    at.z() - egg.getZ() + slot.z() * length);
            float movement = EggClutch.twitch(at.tick(), partialTick, egg.dueTick(), egg.getUUID().hashCode());
            pose.mulPose(Axis.YP.rotationDegrees(slot.yaw() + movement));
            pose.scale(length * 2, length * 2, length * 2);
            shell.render(pose, consumer, light, OverlayTexture.NO_OVERLAY);
        } else {
            pose.scale(.7F, .7F, .7F);
            model.render(pose, consumer, light, OverlayTexture.NO_OVERLAY);
        }
        pose.popPose();
        super.render(egg, yaw, partialTick, pose, buffers, light);
    }

    // Adjacent occupied cells can share an edge or corner without changing the nursery's
    // one-egg-per-cell reservations. Never bridge a diagonal gap, bed height or colony.
    private Offset offset(AntEggEntity egg) {
        long now = egg.level().getGameTime();
        Offset single = new Offset(now, egg.getX(), egg.getZ(),
                new EggClutch.Slot(0, .25, 0, Math.floorMod(egg.getUUID().hashCode(), 180)));
        if (egg.clutch().isEmpty() || !egg.onGround()) return single;
        Offset cached = offsets.get(egg);
        if (cached != null && cached.tick() == now) return cached;
        int x = egg.getBlockX() & ~1;
        int z = egg.getBlockZ() & ~1;
        double y = egg.getY();
        List<AntEggEntity> group = egg.level().getEntitiesOfClass(AntEggEntity.class,
                new AABB(x, y - .01, z, x + 2, y + .01, z + 2),
                other -> other.isAlive() && other.onGround() && egg.clutch().equals(other.clutch())
                        && Math.abs(other.getY() - y) < .001 && (other.getBlockX() & ~1) == x
                        && (other.getBlockZ() & ~1) == z);
        if (group.size() < 2 || group.size() > 4 || !group.contains(egg)) return single;
        group.sort(Comparator.comparing(AntEggEntity::getUUID));
        int mask = 0;
        for (AntEggEntity other : group) mask |= 1 << (other.getBlockX() - x + 2 * (other.getBlockZ() - z));
        if (Integer.bitCount(mask) != group.size() || mask == 6 || mask == 9) return single;
        double cx = x + (mask == 5 ? .5 : mask == 10 ? 1.5 : 1);
        double cz = z + (mask == 3 ? .5 : mask == 12 ? 1.5 : 1);
        for (int i = 0; i < group.size(); i++) {
            offsets.put(group.get(i), new Offset(now, cx, cz, EggClutch.slot(group.size(), i)));
        }
        return offsets.get(egg);
    }

    @Override
    public ResourceLocation getTextureLocation(AntEggEntity egg) {
        return TEXTURE;
    }
}
