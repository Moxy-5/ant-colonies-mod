# King Baboon Tarantula (*Pelinobius muticus*) — Model Workshop Brief

**First Spider & First Eight-Legged Animal** (`antcolonies:king_baboon_spider`, `savanna`, `eight_legged` family).
Inspired by `references/inspiration/king_baboon_spider.png` (hero 3/4 pose, front/side/rear/top/bottom orthos, close-ups of 8 eyes, chelicerae/fangs, setae leg hairs, abdomen patterning, and burrow scene).

## Approved Scale, Proportions & Signature Features (User Approved 2026-11-30)
- **In-game working grid:** `MODEL_SCALE = 0.50` (`32` model px = `1.0` real block, `px = 0.03125` blocks/px).
- **Overall size (`1.0×` adult):** **`0.80` blocks wide** (`25.6` model px legtip-to-legtip), **`~0.76` blocks long** (`~24.3` model px front-leg to rear-leg/abdomen span), **`~0.38` blocks tall** (`~12.2` model px at the abdomen dome & arched knees).
  - Sits right between our `0.50`-block Matabele major ant and `1.4`-block vanilla spider, matches our `0.80`-block river crab's footprint, and fits cleanly into a 1-block-wide savanna burrow entrance.
- **Prosoma (Carapace) & Head:**
  - Low, broad, armored shield carapace (`~6.8 px` wide × `7.6 px` long × `3.5 px` tall) with ventral sternum plate.
  - Raised front ocular ridge holding **8 glossy black 3D eyes in 2 rows** (with crisp painted white specular glints).
  - **2 separately rigged chunky chelicerae** hanging down in front, each tipped with a dark curved obsidian **fang** (`fang_left`/`fang_right`) ready to flare during threat displays and strikes.
- **Plump Rounded Abdomen (Opisthosoma):**
  - Sculpted **layered ovoid dome** (`~8.9 px` wide × `11.2 px` long × `7.9 px` tall, pitched gently upward `~13°` behind the narrow **pedicel waist** joint so it can breathe, bob, and angle back).
  - Built from chamfered octagonal rings (~16 boxes, `0` face clashes) + **2 articulated rear spinnerets** (`spinneret_left`/`spinneret_right`).
- **8 Articulated Walking Legs + 2 Pedipalps:**
  - *(Corrects the reference sidebar's AI typo "16 Legs" to match the artwork's true 8 walking legs + 2 front pedipalps.)*
  - 4 pairs of 3-bone arched legs (`femur -> tibia -> tarsus`) bending cleanly in radial planes with sealed knee/ankle joint collars and dark grounded tarsi (`y = 0.0`).
  - **King Baboon Signature Hind Legs:** **Leg Pair IV is +22% thicker and more muscular** (real *Pelinobius muticus* chunky "drumstick" hind legs for burrow bulldozing & stridulation!).
  - **2 front pedipalps** (`pedipalp_*1 -> *2`), 2 bones each flanking the chelicerae.
- **Setae / Hairs (Stage 3 Detail):**
  - **Alpha-cutout double-sided hair combs/fringes** (thin 0-thickness planes along leg ridges & abdomen crest) delivering the spiky hairy silhouette for only ~26–36 extra boxes (total model well inside the `250` medium/small animal box budget!).

## Box Budget & Palette
- **Box budget:** Target **~140–170 boxes** in Stage 2 Plain Shape, **~190–230 boxes** in Stage 3 Detail (with setae combs, 8 eyes, fangs, spinnerets), well under `250`.
- **Palette (sampled directly from the sheet's 6 swatches):**
  - Pale sand/tan highlights & joint bands `#cd905a`
  - Golden cinnamon `#a65c37`
  - Burnt rust orange `#9f431a`
  - Deep reddish terracotta `#6a2d1b`
  - Dark warm umber `#643929` / `#3a1f14`
  - Near-black obsidian (eyes, fangs, tarsal tips, sternum crevices) `#1e130f`
