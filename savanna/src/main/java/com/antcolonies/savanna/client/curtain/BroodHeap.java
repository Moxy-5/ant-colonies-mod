package com.antcolonies.savanna.client.curtain;

import java.util.ArrayList;
import java.util.List;

import org.joml.Quaternionf;

import com.antcolonies.savanna.curtain.CurtainMotion;
import com.antcolonies.savanna.curtain.CurtainPlan.Size;

/**
 * The young on the room's floor beside the queen, only drawn: heaps of eggs, grubs and pupae sorted by age, as the home's plan
 * has them ({@code docs/plans/driver-ants-game}, the home; the places are Claude's picks).
 */
final class BroodHeap {
    record Young(float x, float y, float z, Quaternionf turn, float tone) {
    }

    record Lot(String model, List<Young> young) {
    }

    static final List<Lot> LOTS = List.of(
            // the model, how many, the heap's middle, how broad, how long and thick one is (model pixels), and its floor (pixels)
            heap("driver_ant_egg", 46, -0.62F, -0.42F, 0.15F, 4.6F, 0.9F, 1.55F, 1),
            heap("driver_ant_grub_hatchling", 12, -0.36F, -0.55F, 0.12F, 4.5F, 2.2F, 0.0F, 2),
            heap("driver_ant_grub", 12, 0.36F, 0.50F, 0.17F, 8.0F, 3.2F, 0.0F, 3),
            heap("driver_ant_grub_mature", 6, 0.66F, 0.46F, 0.17F, 12.5F, 4.0F, 0.0F, 4),
            heap("driver_ant_pupa_small", 7, 0.42F, -0.50F, 0.17F, 12.0F, 2.6F, 0.4F, 5),
            heap("driver_ant_pupa", 6, 0.70F, -0.44F, 0.16F, 12.0F, 2.8F, 0.2F, 6));

    private BroodHeap() {
    }

    /** A low heap: rings of them on the floor, the next layer on top in the hollows, each lying as it fell. */
    private static Lot heap(String model, int count, float x, float z, float broad, float length, float thick, float foot, int salt) {
        List<Young> out = new ArrayList<>();
        float scale = Size.SOLDIER.scale;
        int left = count, layer = 0;
        while (left > 0) {
            int here = Math.max(1, Math.min(left, Math.round(left * 0.62F)));
            float spread = broad * (1.0F - 0.28F * layer);
            for (int i = 0; i < here; i++) {
                float a = (i + 0.4F * CurtainMotion.hash(i, salt * 10 + layer)) * 2.39996F, r = spread * (float) Math.sqrt((i + 0.35F) / here);
                float lean = (layer == 0 ? 0.10F : 0.28F) * (CurtainMotion.hash(i, salt * 10 + 3 + layer) - 0.5F) * 2.0F;
                Quaternionf turn = new Quaternionf().rotationYXZ((float) (Math.PI * 2 * CurtainMotion.hash(i, salt * 10 + 5 + layer)), lean,
                        0.4F * (CurtainMotion.hash(i, salt * 10 + 7 + layer) - 0.5F));
                out.add(new Young(x + r * (float) Math.cos(a), (layer * thick * 0.8F - foot + Math.abs(lean) * length * 0.2F) * scale, z + 0.75F * r * (float) Math.sin(a),
                        turn, 0.93F + 0.1F * CurtainMotion.hash(i, salt * 10 + 9 + layer)));
            }
            left -= here;
            layer++;
        }
        return new Lot(model, List.copyOf(out));
    }
}
