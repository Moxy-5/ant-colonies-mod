# African Cheetah (*Acinonyx jubatus*) — Model Workshop Brief

- **Biome Home:** Golden Grass Plains (`antcolonies:dry_savanna` — signature open-plains sprinter & termite-mound lookout)
- **Family:** `upright_four_legs` (shared GeckoLib + `SteadyController` + `Gaits` + `Turns` + `BlockMoves`)
- **Scale:** `MODEL_SCALE = 1.0` (`16.0 model px = 1.0 block`)
- **Target Proportions (beside Lioness `4.09 × 1.75 b` and Impala `~1.15 b` shoulder):**
  - **Nose-to-Tail Length:** `~2.90–3.05 blocks` (`~46.5–48.8 px`, of which body nose-to-rump is `~1.80 b` and heavy rudder tail is `~1.15–1.25 b`)
  - **Shoulder Height (withers):** `~0.96–1.02 blocks` (`~15.5–16.3 px`) — visibly lighter, sleeker, and slightly lower than our Lioness (`1.12 b` shoulder)
  - **Head Height (top of ears in Idle):** `~1.26–1.34 blocks` (`~20.2–21.4 px`) — graceful ascending neck carrying the compact head proudly above the shoulders
  - **Body Width (narrow athletic greyhound build):** `~0.38–0.44 blocks` (`~6.0–7.0 px` across chest, tapering to `~4.4 px` wasp waist)
  - **Box Budget:** Target `~220–280` cubes (well under `400` large-animal budget), `0` face clashes, exact `minY = 0.000 px`.

## Agreed Reference Breakdown & Fixes (from `cheetah.jpg` + `cheetah_views.jpg`)
1. **Head & Face (Hero Sculpt):**
   - Small, rounded, compact feline skull with a **short, gently downward-sloping narrow muzzle** (`~52%` skull width, ~`2.5–3.0 px` forward of eye plane).
   - **1 px brow shelf** casting natural depth over **360° fur-framed recessed amber-gold eyes** with animated flush `lid_l/r`, sliding `pupil_l/r`, and `brow_l/r`.
   - **Exact Tear Marks (Malar Stripes):** Start at inner bottom corner of each eye, run cleanly down the **vertical side-front crease of the protruding muzzle**, and meet the **outer corners of the mouth**.
   - **Nose & White Whisker-Pad Mouth:** Crisp jet-black trapezoid nose pad high on the muzzle tip; bright creamy-white whisker pads & upper lip directly underneath; dark mouth seam splitting into a slightly recessed creamy-white lower jaw/chin; sealed 3D nested mouth cavity + canines + 2-bone pink tongue.
   - **Ears:** Small, rounded, set high on the upper-back outer corners (black backs, cream inner tufts).
2. **Smooth, Athletic Spine (Fixing the AI Side-View Hunchback!):**
   - **NO boxy high shoulder lump** and **NO upward-spiked hip corner** in standing `Idle`!
   - Smooth, sleek, flexible backline across **`chest` → `waist` (lumbar) → `hips` (croup)** with a gentle natural feline curve flowing into the tail base.
   - **Graceful ascending 2-bone neck** (`neck_base` → `neck_upper`) with just a subtle nape scruff ridge, letting the head ride proudly in `Idle`/`Sit` and lock gyro-level during `Stalk` and `Sprint`!
   - **Deep narrow greyhound ribcage** sweeping cleanly upward into a **high tucked-up wasp waist** (keeping the best proportion from the Side View!).
3. **Slender Sprinter Legs & Cleat Paws:**
   - Long, slender, narrow-set forelegs (`leg_fl_1` upper arm, `leg_fl_2` forearm, `leg_fl_paw` compact oval paw).
   - Spring-loaded S-curved digitigrade hind legs (`leg_bl_1` muscular slanted thigh, `leg_bl_2` angled shin/gaskin, `leg_bl_3` slender metatarsus below crisp backward hock, `leg_bl_paw` compact oval paw).
   - **Compact athletic paws** (closer to the orthographic views than the slightly bulky 3/4 hero paws) with **dark semi-retractable blunt cleat claws** subtly visible at the toe tips for sprint traction!
4. **Heavy 6-Bone Counterbalance Rudder Tail (`tail_1..tail_6`):**
   - Thick, slightly weighted, ~60–65% of body length, sweeping gracefully down and curling softly up at the bright white tip. Ready to stream horizontally and whip sideways as a counterbalance rudder in banked sprint turns!
5. **Spring-Spine Rig Ready for Stage 5 Locomotion:**
   - Multi-segment torso (`waist` root parent → `chest` forebody + `hips` hindbody) + 2-bone `neck_base`/`neck_upper` + 6-bone `tail_1..6` + full digitigrade 3-joint front / 4-joint hind legs so our double-suspension rotary gallop (`stalk → walk → trot → sprint_launch → canter → sprint → sprint_brake` + banked turns) compresses into a hairpin coil and explodes into full horizontal flight with zero gaps or box breaks!
