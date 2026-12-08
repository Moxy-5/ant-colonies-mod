# East African Lowland Honeybee (*Apis mellifera scutellata*) — Model Brief

- **Mod / ID:** `savanna` (`antcolonies:honey_bee`, `six_legged` + `flier` hybrid)
- **Inspiration:** `references/inspiration/honey_bee.png` (user-provided AI reference sheet — hero 3/4, 5 orthographic views, 3 key poses)
- **Unified Budget Mandate (User Approved 2026-12-06):**
  - **24–28 cubes per bee** — ONE single unified model used identically across Hero real mobs (foragers/guards), the `~230`-bee living hive curtain (chunk-baked static resting wall + dynamic active shimmer), and the `~100–130`-bee angry pursuit swarm. Zero low-poly mismatch up close!
- **Scales (`MODEL_SCALE = 0.142`, `112.676 model px = 1.0 block`, `px = 0.008875 blocks/px`):**
  - **Worker:** **`~0.23` blocks** (`~26 px` head-to-tip), **`26` cubes** (`28` with toggleable golden pollen baskets), **`22` bones**.
  - **Drone:** **`~0.28` blocks** (`~31.5 px` at `1.0×` or scaled via dedicated proportions), **`26` cubes** — massive wrap-around compound eyes, broader fuzzy thorax, blunt rounded darker barrel abdomen, no pollen baskets or stinger.
  - **Queen:** **`~0.34` blocks** (`~38 px`), **`27` cubes** — refined head, velvety golden thorax, elongated 4-segment tapered royal amber-gold abdomen extending past her folded wings.
- **Clever 26-Cube Craft Tricks (Matching the AI Sheet on a Tight Budget):**
  1. **3D Fluffy Golden Thorax Mane (`4` cubes total):** `1` solid hunched thorax core + **`3` thin alpha-cutout golden fur-tuft fins** (front collar ruff halo behind the head + 2 angled dorsal-shoulder mane crests) painted with stepped pixel spikes so the bee reads fluffy from every angle without wasting 30 fur cubes.
  2. **Bent Elbowed Antennae (`2` cubes total):** `2` crisp alpha-cutout vertical fin planes painted with sharp `L`-shaped geniculate bee antennae (saves 2 cubes while keeping the exact elbow bend).
  3. **Raised Glossy Compound Eyes (`2` cubes on `1` tilted head):** Vertical oval charcoal-black eyes with a crisp upper-front pixel glint framing a warm golden-brown fuzzy face & tiny dark mandibles.
  4. **3-Segment Curved Tapered Abdomen (`3` cubes, 3 child bones):** Gently downward-arching *scutellata* teardrop with rich espresso-black & honey-gold bands; curls sharply for the `Stinging` pose and pumps for breathing/waggle-dancing.
  5. **Coupled Translucent Veined Wings (`2` cubes total):** Honey bees hook fore+hind wings via hamuli into 1 clean almond silhouette per side — painted with stepped frosted-milk translucent cells and darker pixel veins (`RenderType.entityTranslucent`).
  6. **6 Articulated 2-Segment Banded Legs (`12` cubes):** All 6 legs have jointed femur + tibia/tarsus cubes with the AI sheet's bold dark-espresso & honey-gold knee/ankle stripes; hind tibiae widened for pollen baskets (`+2` toggleable golden saddle-pellets).
- **Render Type:** `RenderType.entityTranslucent` (supports both 100%-opaque alpha-cutout fur/antennae spikes and semi-transparent frosted veined wings on one shared `256×256` RGBA texture).
