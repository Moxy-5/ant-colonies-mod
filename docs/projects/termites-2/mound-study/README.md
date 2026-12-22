# Six cathedrals

The [construction viewer](../Inside-cathedral.html) uses construction.trace and construction.stages from an isolated run of the seed 42 planner. Run `node docs/projects/termites-2/mound-study/build-inside.cjs` with the dependencies below to rebuild the viewer and check each access path.

Open [the standalone viewer](../Mound-viewer.html) in a WebGL 2 browser. No server or network connection is required. [Static comparison](../Mound-comparison.png).

Each of the first five shapes combines a radial base, ridges and tapering columns. The height cap includes the tip. The shaft stops where its four surrounding walls stop supporting a cap. The cutaway removes the front half and highlights the remaining shaft when present. The two-block post is a scale reference.

The viewer uses the project's setting, dry and old soil textures. It approximates slopes, spire tips and growth. Cell counts exclude the hollow shaft and include partial blocks. Treat them as estimates for comparing shapes. The game generator still needs separate checks for construction order, internal access, erosion and colony takeover.

To rebuild, make three 0.187.0 and esbuild 0.28.2 available to this folder and run `node docs/projects/termites-2/mound-study/build.cjs` from the repository root. The source entry is study.mjs. The builder embeds textures, library code and the Three.js license in the HTML file.

## Cathedral

**[Approved mature silhouette](../Cathedral-13.png) · Variant 6 · 12 December 2026.** Select Previous shape to switch between the sixth design and its broader predecessor at the same angle. The mature version is 8 × 10 × 13 with 223 occupied positions and seven open shaft cells. The transfer to gameplay still needs construction, navigation and erosion tests.

The seed_42_cathedral exports are from an isolated variant of MoundPlan at 13 stages. For g equal to the fraction grown and s equal to its square root, use main radius 2.15s + 0.5 and mature taper power 1.05, dome radius 4.1s + 0.6 and dome height 3.2s + 1. Scale side spire offsets by 0.74, radii by 0.78 and heights by 0.9. Use buttress length (5.65 + 0.55 times the original random offset) times s. The mature center uses four pieces. The viewer fits the last chimney within its own cell, narrowing from 8 to 4 pixels. Other mound designs keep their previous proportions.

## Previous shape at 13 blocks

[View the full-block preview](../Current-13.png). Seed 42 was regenerated with MoundPlan.stage using MoundNumbers(13, 2.0F, 0.5F, 3, 13). The viewer loads seed_42_max13_stage_4, 8 and 13 at one block per cell. The older 32-stage exports are retained only for comparison. The isolated exporter used the game planner and its ramp and width calculations. The 32-stage control matched all 1,195 records of the previous export.

The mature raw geometry reaches 14.75 blocks. In the preview, the center mouth at y=13 is omitted and the spire at y=12 ends in a compact chimney with a 10-pixel shoulder and a 6-pixel tube. All other cells retain their positions. This gives 604 occupied cells plus nine open shaft cells, with a 13 × 14 footprint and a height of 13. The weathered view is an illustrative crop. Tunnel blocks show their outer walls. The compact cap is a viewer proposal only.
