package com.antcolonies.savanna.entity;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.LineageBrood;
import com.antcolonies.entity.FedByNurses;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8DepartureLedger;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** An actual retained reproductive adult, not a worker/royal counted by the older population machinery. */
public final class TermiteAlateEntity extends PathfinderMob implements FedByNurses {
    private static final EntityDataAccessor<Byte> ADULT_LOOK =
            SynchedEntityData.defineId(TermiteAlateEntity.class, EntityDataSerializers.BYTE);

    public enum AdultLook {
        FOLDED((byte) 0), AIRBORNE((byte) 1), SHED((byte) 2), SETTLED((byte) 3), UNRESOLVED((byte) 4);
        private final byte code;
        AdultLook(byte code) { this.code = code; }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(ADULT_LOOK, AdultLook.FOLDED.code);
    }

    public AdultLook adultLook() {
        byte observed = entityData.get(ADULT_LOOK);
        return switch (observed) {
            case 0 -> AdultLook.FOLDED;
            case 1 -> AdultLook.AIRBORNE;
            case 2 -> AdultLook.SHED;
            case 3 -> AdultLook.SETTLED;
            default -> AdultLook.UNRESOLVED;
        };
    }

    /** Dormant render projection only; the authorized host supplies a verified entry, never vice versa. */
    public boolean syncDepartureLook(Phase8DepartureLedger.Entry entry, boolean exactSealConfirmed) {
        if (!(level() instanceof ServerLevel) || inertIdentity != null || entry == null) return false;
        var record = entry.progress();
        if (!getUUID().equals(record.member()) || !record.natal().equals(natal) || record.sex() != sex) return false;
        var look = entry.airborne() ? AdultLook.AIRBORNE : record.shedAt() >= 0
                ? (entry.seal() != null && exactSealConfirmed ? AdultLook.SETTLED : AdultLook.SHED)
                : AdultLook.UNRESOLVED;
        if (!canProject(adultLook(), look)) return false;
        entityData.set(ADULT_LOOK, look.code);
        return true;
    }

    private static boolean canProject(AdultLook before, AdultLook after) {
        return (before != AdultLook.SETTLED || after == AdultLook.SETTLED)
                && (before != AdultLook.SHED || after != AdultLook.AIRBORNE);
    }
    @Nullable private UUID natal;
    @Nullable private LineageBrood.Sex sex;
    @Nullable private CompoundTag inertIdentity;
    @Nullable private UUID feeder;
    private long feederUntil;

    public TermiteAlateEntity(EntityType<? extends TermiteAlateEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 6).add(Attributes.MOVEMENT_SPEED, .12);
    }

    public void bind(UUID member, UUID natal, LineageBrood.Sex sex) {
        if (this.natal != null || inertIdentity != null) throw new IllegalStateException("Alate already bound");
        setUUID(member);
        this.natal = natal;
        this.sex = sex;
    }

    @Nullable public UUID natal() { return natal; }
    @Nullable public LineageBrood.Sex sex() { return sex; }

    @Override
    public void tick() {
        if (!(level() instanceof ServerLevel server)) {
            super.tick();
            return;
        }
        var outbound = Phase8Development.departedBody(server, this);
        if (outbound != null) {
            setNoGravity(outbound.airborne());
            if (outbound.airborne()) setDeltaMovement(Vec3.ZERO);
            syncDepartureLook(outbound, false);
            super.tick();
            return; // the C3 controller, not the body, drives bounded flight/tandem movement
        }
        if (!Phase8Development.ownsBody(server, this)) {
            if (Phase8Development.allowFailedBodyGravity(server, this)) {
                getNavigation().stop();
                setNoGravity(false);
                setDeltaMovement(0, Math.max(-.45, Math.min(0, getDeltaMovement().y)), 0);
                resetFallDistance(); // this controlled withdrawal is not a damage/food event
                super.tick();
                resetFallDistance();
            } else if (!isRemoved()) Phase8Development.retireUnownedBody(server, this);
            return;
        }
        setNoGravity(false);
        entityData.set(ADULT_LOOK, AdultLook.FOLDED.code);
        super.tick();
        if (!isNoAi() && tickCount % 20 == 0 && (getNavigation().isDone() || tickCount % 100 == 0)) {
            var path = Phase8Development.reservePath(server, this);
            if (path != null) getNavigation().moveTo(path, 1.0);
        }
    }

    @Override
    public boolean wantsFood() {
        return level() instanceof ServerLevel server && Phase8Development.adultHungry(server, this);
    }

    @Override
    public void takeFood() {
        if (level() instanceof ServerLevel server) Phase8Development.feedAdult(server, this);
    }

    @Override public boolean hasFeeder(long now) { return feeder != null && now < feederUntil; }
    @Override public void claimFeeder(UUID nurse, long until) { feeder = nurse; feederUntil = until; }
    @Override public void releaseFeeder(UUID nurse) { if (nurse.equals(feeder)) feeder = null; }

    @Override
    public void die(DamageSource source) {
        var origin = natal;
        var member = getUUID();
        var role = sex;
        super.die(source);
        // bodyDied rechecks the exact registered HOME or departed owner.
        if (dead && !isAlive() && origin != null && origin.equals(natal) && member.equals(getUUID())
                && role == sex && level() instanceof ServerLevel server) Phase8Development.bodyDied(server, this);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (inertIdentity != null) {
            for (String key : inertIdentity.getAllKeys()) tag.put(key, inertIdentity.get(key).copy());
        } else if (natal != null && sex != null) {
            tag.putUUID("lineageNatal", natal);
            tag.putString("lineageSex", sex.name());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        // A tracked client must not briefly see folded wings on a reloaded already-shed body.
        // Only a positively rejoined HOME/DEPARTED row projects its ordinary appearance.
        entityData.set(ADULT_LOOK, AdultLook.UNRESOLVED.code);
        try {
            if (tag.getAllKeys().stream().anyMatch(k -> isReservedIdentityKey(k)
                    && !k.equals("lineageNatal") && !k.equals("lineageSex"))) {
                throw new IllegalArgumentException("Unsupported alate identity metadata");
            }
            natal = tag.getUUID("lineageNatal");
            sex = LineageBrood.Sex.valueOf(tag.getString("lineageSex"));
            inertIdentity = null;
        } catch (IllegalArgumentException malformed) {
            natal = null;
            sex = null;
            inertIdentity = new CompoundTag();
            for (String key : tag.getAllKeys()) {
                if (isReservedIdentityKey(key)) inertIdentity.put(key, tag.get(key).copy());
            }
            entityData.set(ADULT_LOOK, AdultLook.UNRESOLVED.code);
        }
    }

    private static boolean isReservedIdentityKey(String name) {
        return name.startsWith("lineage") || name.startsWith("phase8Alate");
    }
}
