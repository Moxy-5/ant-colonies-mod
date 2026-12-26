package com.antcolonies.savanna.client.trunk;

import javax.annotation.Nullable;

import com.antcolonies.savanna.animal.AfricanElephantEntity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The live places a trunk scene's tip goes to, by the name the scene gives them ({@code MARKS} in the scene's Python file). Whom
 * or where: {@link AfricanElephantEntity#aimAt}. Places on an elephant are the bull's pixels, fitted to its own size.
 */
final class TrunkMarks {
    private TrunkMarks() {
    }

    /** Where a mark is now, or null: there is none (whom it was after is gone). */
    @Nullable
    static Vec3 find(AfricanElephantEntity e, String name, float pt) {
        if (name.equals("point")) {
            return e.aimedPoint();
        }
        Entity on = e.aimedAt();
        if (on == null) {
            return null;
        }
        if (on instanceof AfricanElephantEntity other) {
            TrunkPlay play = TrunkPlay.of(other);
            return switch (name) {
                case "mouth" -> play.onHead(other, 0, 43.5, -51, pt);
                case "head" -> play.onHead(other, 0, 80, -44, pt);
                // midway between the two faces, where two trunks meet
                case "between" -> play.onHead(other, 0, 50, -58, pt).lerp(TrunkPlay.of(e).onHead(e, 0, 50, -58, pt), 0.5);
                default -> TrunkPlay.onBody(other, 0, 74, -8, pt);           // "back"
            };
        }
        if (on instanceof Player p && name.equals("fruit")) {            // what he holds out to it, a little before his hand
            Vec3 hand = p.getRopeHoldPosition(pt), to = e.getPosition(pt).subtract(hand).multiply(1, 0, 1).normalize();
            return hand.add(to.scale(0.35));
        }
        return switch (name) {
            case "hand" -> on instanceof Player p ? p.getRopeHoldPosition(pt) : on.getEyePosition(pt);
            case "back" -> on.getPosition(pt).add(0, on.getBbHeight(), 0);
            default -> on.getEyePosition(pt);
        };
    }
}
