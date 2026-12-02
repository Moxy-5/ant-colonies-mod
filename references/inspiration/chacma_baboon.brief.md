# Chacma Baboon (*Papio ursinus*) — Model Workshop Brief

**First Monkey & First Primate** (`antcolonies:chacma_baboon`, `savanna`, `upright_four_legs` family).
Inspired by `references/inspiration/chacma_baboon.png` (Hero 3/4 rocky kopje troop render, 3/4/Front/Side/Back showcase views, 8-swatch palette, 4 close-ups, Size chart vs Steve, and 5 pose thumbnails).

## Approved Scale, Proportions & Signature Features (User Approved 2026-12-01)
- **In-game working grid:** `MODEL_SCALE = 0.50` (`32` model px = `1.0` real block, `px = 0.03125` blocks/px).
- **Overall Adult Male Size (`1.0×`):**
  - **Crest height:** **`~1.22` blocks** (`~39.0` model px at top of shaggy head/shoulder mantle; matches `0.69 × Steve` on the sheet's Size graphic, shoulder height `~1.00–1.05` blocks).
  - **Body length (snout to rump):** **`~1.54` blocks** (`~49.2` model px); **total length (snout to tail arch):** **`~1.88` blocks** (`~60.0` model px, matching `Side` W/H = `1.538`).
  - **Width:** **`~0.78` blocks** (`~24.8` model px) across the broad shaggy front mantle, tapering to **`~0.67` blocks** (`~21.5` model px) across the leaner hindquarters (`Front` W/H = `0.636`, `Back` W/H = `0.552`).
- **Sloping Front-Heavy Silhouette:**
  - Broad muscular shoulders & cascading shaggy mantle (`~0.95H`) sloping cleanly down to trimmer hindquarters (`~0.75H`) with a high, tucked-up athletic waist (`~0.38–0.41H` belly clearance).
  - **100% solid sculpted shingled voxel layers** for the shaggy head ruff, shoulder cape, chest mantle, back ridge, and limb cuffs (zero alpha-cutout planes; crisp chunky Minecraft voxel look).
- **Dog-Like Face, Brow Shelf & Canine Threat Jaw:**
  - Steeply pitched dark charcoal muzzle (`~26–30°` down) with maxillary snout-bridge ridges and two recessed front nostrils.
  - Heavy overhanging shaggy brow ridge shadowing deep-set **warm amber-brown eyes** (`#c87d28`) with articulated brows, lids, and tracking pupils.
  - Full interior mouth (crimson palate, pink tongue, gleaming ivory **upper & lower dagger canines**) — 100% sealed at rest, opening `~55–65°` for **Threat Display (Yawn)** and alarm barks.
- **Primate Extremities, Callosities & Broken Tail:**
  - **Pelvis-anchored spine** (`pelvis -> waist -> chest -> shoulders -> neck -> head`) capable of transitioning smoothly between horizontal quadruped `walk`/`run`, upright seated `sit`/`threat_display`, and low hunched `forage`.
  - **Grasping dark hands & feet:** Plantigrade palms/soles with **4 separated sculpted fingers/toes + inward opposable thumb/hallux** grounded cleanly at `y = 0.0` at rest and curled/lifted during foraging, eating, grooming, and threat poses.
  - **Twin sculpted ischial callosity pads:** Rounded dusty-rose cushions (`#b77b7d` / `#9b6469`) under the tail root on the rear pelvis.
  - **5-bone "broken-stick" tail (`tail_1..5`):** Rises steeply (`~0.75H -> ~0.92H`), arches sharply backward, and drops straight down behind the rump.

## Box Budget & Palette
- **Box budget:** Target **`~110–145` boxes** in Stage 2 Plain 3D Shape, **`~260–320` boxes** in Stage 3 Detail (well inside the `400` large-animal cap and light enough for social troops of 6–10 baboons).
- **Palette (sampled directly from the sheet's 8 swatches):**
  - Dark charcoal-umber (face, hands, feet, crevices): `#423735`
  - Dusty slate-brown (snout bridge, forearms, shins): `#65544d`
  - Deep warm umber (undercoat shadows): `#694f40`
  - Rich earthy olive-brown (primary mid-coat): `#846344`
  - Grizzled khaki-buff (upper coat & mantle layers): `#a78f6d`
  - Pale sunlit sand/cream (shaggy cape tips & highlights): `#ceae88`
  - Dusty rose pink / mauve (rump callosities): `#b77b7d` / `#9b6469`
  - Accents: `#c87d28` (amber irises), `#f0ebe1` (canines), `#8f3e45` (inner mouth/tongue)
