# African Honey Badger / Ratel (*Mellivora capensis*) — Model Brief

- **Family:** `upright_four_legs` (Savanna solitary omnivore, fearless beehive raider, snake fighter, and heavy burrower; interacts directly with our East African Lowland Honeybees & Savanna Beehives).
- **Inspiration Sheet:** `references/inspiration/honey_badger.png` (Hero 3/4, Trot, Wide Snarl, Digging, Front, Back, Left, Right, Head Detail, Claw Detail).
- **Scale (`MODEL_SCALE = 1.0`, `16 model px = 1.0 real block`, `px = 0.0625 b/px`, `TEXELS = 4.0`):**
  - **Adult Honey Badger:**
    - Total length (nose-to-tail-tip): **`~1.75` blocks (`28.0 px`)** — nose-to-rump `~1.35 b` (`21.6 px`) + bushy drooping tail `~0.40 b` (`6.4 px`).
    - Height (paw pad to arched silver back peak): **`~0.70` blocks (`11.2 px`)** — belly clearance `~0.24 b` (`3.8 px`), matching the inspiration ortho ratio `H/L ≈ 0.39`.
    - Width (broad muscular shoulders): **`~0.55` blocks (`8.8 px`)** — front ortho ratio `W/H ≈ 0.76`, matching the inspiration sheet (`0.74–0.76`).
  - **Savanna Scale Fit:** Stocky, low-slung armored tank sitting cleanly above Scrub Hare (`0.81 b`), compact beside Leopard Tortoise (`1.48 b`), and lower/tighter than Warthog Boar (`~2.5 b`) and River Otter (`2.6 b`).
- **Box Budget:** Medium animal (`<= 250` boxes target; `100%` solid opaque RGB texture, `game_faces=True`, `0` face clashes).
- **Stage 1 Focus — Head Shape (First Step):**
  1. **Low, broad, wedge-domed skull:** Wide across cheekbones/temples (`~6.4 px`) and low-profile (`~4.4 px` tall) — never tall/dog-like or round/bear-like.
  2. **Continuous silver-white crown helmet:** Gently arched multi-tier silver-ash dorsal mantle cap wrapping over the skull crown and stopping sharply at the forehead brow ridge (signature high-contrast white-over-black mask).
  3. **Deep-set fierce eyes & angled scowling brows:** Carved 3D orbital alcoves recessed beneath heavy downward-angled black brow shelves (`brow_l`/`brow_r`), dark obsidian eyes with crisp upper-outer white highlight, blinking eyelids (`lid_l`/`lid_r`), and articulated pupils (`pupil_l`/`pupil_r`).
  4. **Compact blunt rectangular snout & sculpted nose pad:** Short sturdy muzzle (`~38%` of head length) tapering smoothly from broad cheeks to a boxy projecting charcoal nose pad with two sculpted recessed dark nostrils.
  5. **Tiny flush C-ridge ears (`ear_l`/`ear_r`):** Real *Mellivora capensis* virtually earless anatomy — low thick dark crescent ridges tucked flush against the temples right below the silver mantle line (protruding only `~0.55 px`).
  6. **Heavy crushing jaw & sealed 3D snarl mouth (`jaw`, `tongue`):** Thick muscular lower jaw merging seamlessly into a massive bull-neck; 100% hidden when closed, opening cleanly to reveal 2 upper + 2 lower curved ivory canines, lower incisor row, rosy vaulted palate, and curved tongue.
- **Full-Body Roadmap (Stages 2–5 after Head Approval):**
  - **Stage 2–3 (Full Body & Detail):** Thick loose-skinned bull-neck, low arched barrel torso (`chest` → `waist` → `hips`) draped in the stepped silver-white dorsal cape, bow-legged muscular limbs (`upper` → `lower` → `paw`), wide splayed forepaws with **4 long curved bone-ivory digging claws** (matching `Claw Detail`), and a 3-bone bushy tapering tail (`tail_1..3`).
  - **Stage 4 (Paint):** Crisp 4-texel/px opaque pixel art — weathered silver-ash/ivory mantle with crisp bright border contrasting sharply against deep charcoal-jet ventral fur, bone-ivory claws & fangs, rosy-plum mouth interior.
  - **Stage 5 (Animations & Block Moves):** `idle`, rolling `walk`, relentless `trot`, `charge_run`, `dig_burrow`, `hive_raid_swipe` / `hive_reach`, `snarl_threat`, `bite_lunge`, `shake_off` (bee/dirt shake), `eat_honey`, `rest_down`/`rest`/`rest_up`, `death`, plus 1-block `step_up_1000` / `step_down_1000` (`block_moves/honey_badger.json`).
