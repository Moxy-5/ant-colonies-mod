# African Rock Python (*Python sebae*) — Model Workshop Brief

**First Snake & First Legless Animal** (`antcolonies:african_rock_python`, `savanna`, `legless` family).
Inspired by `references/inspiration/african_rock_python.png` (hero render, head detail, open mouth, crawling S-curve, constriction wrap, top/side/bottom orthos, front/3/4/rear head views, and pattern strip).

## Approved Scale, Build & Growth Curve (User Approved 2026-11-29)
- **In-game working grid:** `MODEL_SCALE = 1.0` (`16` model px = `1.0` real block, `px = 0.0625` blocks/px).
- **Base `1.0×` model length:** **`8.0` blocks** (`128.0` model px snout-to-tail tip).
- **Body build:** **Hero Heavy (`~14.5:1` length-to-width)** — thick, muscular heavy-bodied constrictor (wider than tall, flattened ventral belly scutes):
  - At base `8.0` blocks (`1.00×`): mid-body girth **`0.55b` wide × `0.47b` tall** (`8.8 × 7.5` px); lance-shaped head **`0.66b` long × `0.48b` wide × `0.29b` tall** (`10.6 × 7.6 × 4.6` px); pinched neck **`0.33b` wide**.
- **Growth scaling in-game (`0.50×` → `1.50×`):**
  - **Juvenile (`0.50×`–`0.65×`):** `4.0–5.2` blocks (`0.28–0.36b` thick)
  - **Normal Adult (`0.75×`–`1.00×`):** `6.0–8.0` blocks (`0.42–0.55b` thick)
  - **Large Mature Adult (`1.15×`–`1.25×`):** `9.2–10.0` blocks (`0.63–0.69b` thick)
  - **Ancient Giant (`1.40×`–`1.50×`):** `11.2–12.0` blocks (`0.77–0.83b` thick — apex trophy giant)
- **Segmentation:** **18 overlapping rounded spine segments** (`neck_1..2`, `body_1..10`, `tail_1..5` + `head`) = `~0.44b` per segment at `8b` (`~0.67b` at `12b`) for gap-free S-slither over 1-block hills and tight multi-loop constriction coils.

## Box Budget & Rig Architecture
- **Box budget:** `large animal` = **`400` boxes max** (target **~280–330 boxes**).
- **Hero Head & Lidless Snake Eye Rig (Stage 1: Dedicated Snake Eye Lab):**
  - Broad triangular/lance-shaped python skull narrowing cleanly to a pinched neck; blunt snout with recessed dark nostrils, subtle labial pit detail, and rostral tongue notch.
  - **Real-snake lidless eyes (NO blinking eyelids):** Glossy convex 3D orb (spectacle/brille) nestled inside a shadowed dark-scale orbital socket beneath an overhanging supraocular brow ridge, with dedicated high-res UV density (`_texels = 6.0–8.0`), golden-amber radial iris + glossy catchlight, and animated vertical cat-slit `pupil_left`/`pupil_right` (daylight narrow slit ↔ ambush/night wide dilation + subtle gaze tracking).
  - Wide-gape articulated `jaw` (`65°–80°` opening), fleshy dusty-pink mouth interior & ridged palate, recurved ivory python teeth/fangs (100% hidden at rest), and a 2-bone forked tongue (`tongue_base` → `tongue_fork`) that flicks cleanly out through the rostral notch with the mouth closed.
- **Reusable Library Part:** Once approved in the Snake Eye Lab, promote the chosen eye into `snake_eye()` in `tools/model_parts.py` for future snakes (Black Mamba, Puff Adder).

## Pattern & Palette
- Iconic *Python sebae* dark chocolate **spearhead crown blotch** bordered by warm golden-tan stripes, bold dark **loreal/postocular eye-mask stripe** flowing straight through the eye socket, irregular **chocolate-brown dorsal saddles & lateral ocelli** edged in luminous golden-ochre on an olive-tan ground, and crisp **pale creamy-ivory ventral belly scutes** underneath.
