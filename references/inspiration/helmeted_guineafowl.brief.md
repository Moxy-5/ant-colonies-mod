# Helmeted guineafowl (Numida meleagris), the python's first prey: remade from the AI picture (2026-11-30)

The user threw the first models out ("start from scratch... the wide white eyes are wrong, the shape of the comb is wrong and many other things... I don't care about the model limit"). The new one is made from the user's AI sheet only (`helmeted_guineafowl_ai_sheet.png`, its four views cut out in `helmeted_guineafowl.png`). The real bird's photo (`helmeted_guineafowl_photo.jpg`) stays as a reference. Animals are fun first, so the AI picture's look wins wherever it differs from the real bird.

# What the three looks over the AI picture found (what the first models got wrong)
1. **The whole bird.** The head is big: the face alone is about a quarter of the body's length, a chunky Minecraft head, not a real bird's tiny one. The neck is short and thick, dark mauve without spots; its front runs straight down into a tall breast. The body is a round egg, highest over the shoulders, the tail drooping down to about a third of the height. The feathers lie in tiers like roof tiles, each tier's lower edge standing out one pixel. The folded wing is its own plate on the side. The legs are thick, straight, taupe and faintly banded; three long front toes and a short back toe.
2. **The head.** The eye is a big black square, about a third of the face's height, in the front upper third of the face, in a thin ring of paler blue. It is not a white patch. The face is three blues (pale round the eye and above, mid blue on the cheeks, darker blue low and at the back), with a dark nape at the back. The horn (casque) is a tall golden blade, 4 pixels wide, as tall as two thirds of the face. Its base runs along the crown from above the eye to the back of the head; it leans back, its tip at the back top, golden at the top and red-brown at the base. The beak is a big hooked coral-red beak. Two red wattles hang from the corners of the mouth (left off the model at the user's word, 2026-11-30). A fan of thin dark quills spreads back and out from the back of the head (left off the model at the user's word, 2026-11-30).
3. **Colour and surface.** The body is purple-charcoal, not grey. The spots are small cream squares, one pixel each, about three pixels apart, one row to each feather tier. Faint pixel noise covers every surface, with no stripes.

# Size and grid (my picks)
- **1.125 blocks beak to tail (18 model pixels), about 1.1 blocks tall to the horn's tip.** That is the size last asked for (bigger than the first 0.94).
- **Cubes of a third of a model pixel (48 a block), one texture pixel each.** The AI picture's own pixel is about that size, which lets the spot spacing and the eye be drawn the way the picture draws them. The bird is 54 cubes long, the body 26 across, the head 8 across.
- **Built cube by cube from the picture.** The side, front and back views were read onto that grid, and the body is carved from them, so its outline is the picture's. Then the cubes are merged into as few boxes as possible.
- The box count does not matter (the user, 2026-11-30).

# Bones
Root, body, tail, lower neck, upper neck, head (with the horn and the upper beak), lower beak, tongue, two folded wings (each shoulder and hand), two legs (feathered thigh, bare shank, foot).

# The beak (2026-11-30)
Remade at the user's word, "similar" to Neon's eagle beak. Neon's maker read as a shrimp's tail on a beak this short, so four were tried (v5 to v8); the user first picked v8 (a few big pieces), then changed to v6: Neon's curved beak filled with the head's own cubes, coral, with a fleshy base and nostril slits and a lower beak that opens.

# The horn (2026-11-30)
Rethought from the user's photo of a real bird's head ("like a boney fang or like an upside down shark tooth"): in the photo the casque is a flat-sided tooth rising from the crown, its base from just in front of the eye to the back of the crown, the front edge long and bowed out, the back edge short, the tip leaning back over the nape, blunt and rounded, about as tall as the head; deep red where it meets the skin, orange-brown, tan, pale bone at the tip, with faint streaks running up it. Built of cubes half the head's, filled from a smooth tooth shape. Of five shapes tried (v9 the photo's, v10 great white, v11 tiger shark, v12 fang, v13 tall blade) the user picked the photo's, made a little thicker (v14): 1.33 px across at the crown, as tall as the head.

# The eyes and the feet (2026-11-30)
Brought to life at the user's word. Each eye has a white pupil fixed in its middle (it began as a painted glint in the top row, v15; slid round to look about in v17, which looked weird, so still again in v19; in v20 its white face was brought up to the sunken eye's opening, so it shows in the middle from every side). Each eye has an upper lid (one row) and a bigger lower lid (two rows), hidden in the head while open; the blink slides them shut in two ticks, holds one and opens in three; shut, pale blue skin with a dark line where they meet. The feet are turned out 15 degrees about the legs, as the picture's front view shows them (and a real guineafowl stands), so the two inner toes no longer cross: the feet 0.47 px apart at the closest.

# Clips later
Idle, walk with the head bobbing, run, peck, scratch, drink, the alarm call, mobbing a snake, flying up into a tree, roosting, dust bathing, death; later the eagle's swoop and the python's strike.
