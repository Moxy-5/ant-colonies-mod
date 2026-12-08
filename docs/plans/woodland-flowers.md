# Woodland Flowers Pack — Master Plan (4 Savanna Woodland Species)

**Created:** 2026-12-07 (Neon Studio + User planning session)
**Branch:** `neon/studio` (block models, textures, item icons, perches, physics profiles) → handoff to Claude for Java blocks, worldgen & `LilySway` / `PlantSwayEngine` wiring.
**Aligns with:**
- `docs/plans/dry-savanna.md` (Step 1: Woodland first — every flower marked **Woodland** from day one so they stay in the woodland band when Dry Savanna arrives)
- `docs/PLANT-MAKER-ENGINE.md` (Savanna Lilies V2.2 3D sculpted craft, 5-stage pipeline, automated zero-clip gate, `PlantSwayEngine` physics + Flush Cardinal Wall-Hugger forms)
- `docs/plans/lilies-and-moth.md` (`#antcolonies:nectar_flowers`, Sodom Apple host plant for Death's-Head Hawk Moth)
- `docs/plans/east-african-honey-bees.md` (`flower_forage` bee perches)

---

## 1. Approved Craft Standard (User Pick, 2026-12-07)

- **Savanna Lilies V2.2 3D Sculpted Craft (`docs/PLANT-MAKER-ENGINE.md`):**
  - Individual 3D angled petals & foliage (`6°`-quantized `neoforge:composite` Y-parts + legal single-axis tilts `{-45, -22.5, 0, 22.5, 45}`).
  - Dedicated supersampled (`4×4` SSAA) petal/leaf/bud/fruit regions packed on power-of-16 RGBA sheets (`4`-texel grid padding + RGB edge-bleed for zero `cutout_mipped` mipmap halos).
  - **5 Growth Forms (`0..4`) per flower**, including **1 dedicated Flush Cardinal Wall-Hugger Form** (`facing = 0.0°` `+X`, `back_x_min >= -7.5 px`).
  - **Data-driven `PlantSwayEngine` / `LilySway` physics profile** exported in every `grown_*.json`.
  - **Zero-Clip Gate (`verify`):** `0` bloom overlaps, `0` stem-to-petal cuts, `<= 0.10 px` max attach gap, 100% Minecraft 1.21.1 legal (`[-16, 32]`, UVs `[0, 16]`, soft-herb face budget `<= ~340` faces).

---

## 2. The 4-Flower Woodland Roster (Stage 0 Brief)

| # | Block ID | Real Inspiration | Woodland Niche & Color Pop | Height (Grown) | Stages | Physics Family | Ecosystem Role |
|---|---|---|---|---|---|---|---|
| 1 | `antcolonies:sodom_apple` | Sodom Apple (*Solanum incanum*) | Sunny glades & path edges — **royal-purple 5-petal stars + bright gold stamen cones** & yellow apples on velvety sage-emerald lobed leaves | `0.65–0.92 b` | `leafy`, `buds`, `flowering`, `fruiting` (+ `young`, `sprout`) | `woody_shrub` (light herb-shrub, `16°` tilt, `2.2°` breeze) | `#antcolonies:nectar_flowers` (Honey Bees, Sun Beetles); poisonous to grazers; future Death's-Head Hawk Moth caterpillar host |
| 2 | `antcolonies:lions_ear` | Lion's Ear / Wild Dagga (*Leonotis leonurus*) | Sunny woodland meadows & mound edges — **tall vertical tiered fiery tangerine-orange blossom whorls** emerging from spiky calyx globes | `1.05–1.38 b` | `leafy`, `buds`, `early`, `full`, `seed` (+ `young`, `sprout`) | `soft_herb` (`28°` whippy tilt, `3.6°` breeze) | `#antcolonies:nectar_flowers` flagship bee & Hawk Moth spire; architectural bronze seed spheres |
| 3 | `antcolonies:sun_daisy` | African Sun Daisy / Barberton Daisy (*Gerbera jamesonii*) | Low sunny glade carpets between thickets — **vivid coral-magenta / sunset-pink 12-ray 3D sunbursts** with golden-halo centers over dark-emerald scalloped rosettes | `0.48–0.72 b` | `leafy`, `buds`, `flowering`, `seed` (+ `young`, `sprout`) | `soft_herb` (`24°` tilt, `3.2°` breeze) | `#antcolonies:nectar_flowers` (Honey Bees, Sun Beetles); fluffy ivory-cream 3D pappus seed puffs in `seed` stage |
| 4 | `antcolonies:african_lily` | African Lily / Agapanthus (*Agapanthus africanus*) | Dappled umbrella-thorn shade, thicket edges & pan approaches — **electric cobalt-violet 3D trumpet umbel globes** above glossy dark strap-leaf fountains | `0.92–1.28 b` | `leafy`, `buds`, `flowering`, `pods` (+ `young`, `sprout`) | `soft_herb` (`25°` tilt, `2.8°` breeze) | `#antcolonies:nectar_flowers` (Honey Bees, Death's-Head Hawk Moths); cool blue-violet shade contrast |

---

## 3. Workshop Stages

1. **Stage 1 — Hero Blooms & Texture Atlases (`woodland_flowers_stage1_studio.html`):** Build and paint the 4 supersampled RGBA sheets + true 3D sculpted hero blooms (plus hero fruit/seed/foliage accents) and inspect in a live 3D sidebar studio (Macro 360°, 12-block mipmap check, Steve & Bee scale) → **User OK**.
2. **Stage 2 — All 5 Forms × Stages + Zero-Clip Gate (`woodland_flowers_stage2_studio.html`):** Grow all 5 forms (incl. Flush Wall-Hugger) × all lifecycle stages + `young` + `sprout` for all 4 species; pass `python tools/woodland_flowers.py verify` with `0` clips, `0` cuts, `<= 0.10 px` gaps, and `0` Minecraft legality errors → **User OK**.
3. **Stage 3 — Game Export & Handoff:** Export all composite models, sheets, particle icons, `16×16` planting/drop item icons, blockstates, and spatial `data/antcolonies/<flower>/*.json` (with `perches`, `outlines`, `guards`, `facing`, and `physics`); write `docs/handoff/woodland_flowers.md`; update `docs/HANDOFF.md` & `docs/LIVING-THINGS.md`; commit & push on `neon/studio`.
