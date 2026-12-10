# Babies and the missing life: a round-up of every animal (planned 2026-12-10, nothing built yet)

The user, 2026-12-10: "Give a well thought thorough plan of all the behaviors and babies we need to add to all the living
things ive added recently ... what the babies eat where do the babies live what behaviors and animations need to be added
what things do i need ... this list is only for the current things ive missed along the way so first check whats missing."

Animals are fun first (the rule in `CLAUDE.md`): real life is the inspiration, "(real)" marks a real behaviour used because
it makes the game better, and every number is my pick. Ants and termites are not in this list (their own plans: the alates
and founding in M9.5). Plants are in it only where an animal should eat them. New animals (the honey badger and elephant
Neon is making, the mayflies and water bug asked of Neon) are not in it: only what is already in the game.

## How it was checked

Every animal in the game (29 kinds) and the one made but never put in (the leopard tortoise): its life file
(`data/antcolonies/animal_life/`), its code, its clip file against the clips the code really plays, its plans, Neon's
cards and the request board (`docs/HANDOFF.md`), what `neon/studio` holds that is not merged, and the open bugs. Four
readers took the four groups (river; big land animals; python, eagle and bees; spider and insects); I checked the
surprising findings in the code myself (the crocodile's prey rule, the otter pups and young catfish never feeding).

---

## Part 1. What is missing

### The whole picture

| Animal | Babies in the game today | Born in play? | Baby's own look in the game | What hunts it | Biggest gap |
|---|---|---|---|---|---|
| **River** | | | | | |
| Nile tilapia | fry in her mouth, young fish | yes | young paint; the brooding mother | catfish, crocodiles, otters, bull shark | small: the fry are nobody's food yet |
| River catfish | dark young | yes, rainy nights | young paint | crocodiles, bull shark | its young never eat |
| Nile crocodile | hatchlings, teens | yes, sand bank nests | teen model, hatchling paint | other crocodiles (hatchlings only) | the old giant; cannot take land animals (**bug**) |
| River crab | babies riding their mother | yes | none (grown model small) | monitor, otters, bullfrogs | its burrow |
| River snail | babies | yes | none | crabs, monitor, bullfrogs | nothing big |
| Bullfrog and tadpole | tadpoles, froglets | yes, in rain | the tadpole's own model | crocodiles, monitor, otters, catfish | froglets go for prey bigger than themselves |
| Nile monitor | none | no | hatchling and teen made offline only | nothing | its whole life cycle (the life plan's step 5) |
| Hippo | none | no | calf and teen made offline, **waiting for your look since 2026-11-21** | nothing | calves |
| Otter | pups, from the spawner only | no | none | nothing | pups have no mother, never eat, no den |
| Bull shark | none | no | none | nothing | pups |
| River barb | none | no | fry, female and breeding male made offline | hatchling crocodiles, catfish, frogs, otters, shark | breeding |
| Distichodus | none | no | none | crocodiles, shark | breeding |
| Fly cloud | (refills one fly a minute) | - | - | frogs, barbs, young crocodiles, dragonfly | lives only by the river |
| **Land** | | | | | |
| Cape buffalo | calves, teens | yes | Neon's calf | lions | calves never suckle or eat; no wallow |
| African lion | cubs, laid with new land only | no | Neon's cub; the subadult coat is made but unused | nothing | cubs never grow up; no births; hunt buffalo only |
| Impala | fawns | yes | Neon's fawn | **nothing** | its hunters (its step 4); `hide` and `suckle` owed by Neon |
| Warthog | piglets, laid with new land only | no | Neon's piglet | **nothing** | births (its step 3); its hunters; burrow part D |
| Scrub hare | leverets, from the spawner only | no | none | martial eagle (rarely) | breeding; eats nothing at any age |
| **Others** | | | | | |
| Rock python | young, from the spawner only | no | none | nothing | **no prey at all**; no eggs |
| Martial eagle | egg, chick, pale juvenile | yes | hatchling, brancher, juvenile coat | nothing | hares only and rarely (BUGS 538); its young fly off and vanish |
| Honey bees | brood only as a number | hives grow and swarm | - | nothing (the moth robs honey) | brood never seen; nothing eats bees |
| King baboon spider | spiderlings from spawn eggs only | no | none | nothing | never comes back once killed; spiderlings cannot hunt |
| Armored ground cricket | none | no | none | spider | nymphs |
| Picasso shield bug | none | no | none | none (spat out) | nymphs |
| Sun beetle | none | no | none | spider | grubs; fallen fruit |
| Savanna locust | none | no | none | **nothing** | hoppers; a hunter |
| Rhinoceros beetle | none | no | none | **nothing** | grubs in rotting wood; a hunter |
| Dragonfly | none | no (her egg dips leave nothing) | none | nothing | nymphs |
| Death's-head hawk moth | none | no | none | nothing | the caterpillar on the Sodom apple |
| Leopard tortoise | **in the game since 2026-12-10** (`claude/leopard-tortoise`, `docs/plans/leopard-tortoise-game.md`) | - | - | - | Neon's model and 12 clips; no eggs yet |

### What runs through all of them (nine findings)

1. **Groups that can never come back.** Lions, warthogs, hippos and spiders are laid with new land and kept for good, but
   none is ever born again in play, and an eagle's young flies away and vanishes. Kill a pride, a warthog family, a hippo
   pod or a spider and that land stays empty forever. Hares, otters, the python and the insects are refilled by the
   spawner but never breed, so you never see a birth.
2. **Hunters with nothing to hunt, animals nothing hunts.** The python has no prey at all (the warthogs and impala run
   from it for nothing). Lions hunt only buffalo, the eagle only hares (and rarely, BUGS 538), the spider crickets and
   sun beetles. Nothing eats the impala, warthog, monitor, otter, locust, rhinoceros beetle, dragonfly, moth or bees.
3. **A bug: crocodiles cannot take any of our land animals.** A crocodile only hunts Minecraft's own kind of animal
   (`CrocodileEntity.isPrey` asks for Minecraft's `Animal`); the impala, warthog, buffalo and hare are built on another
   base (`PathfinderMob`), so they never count. BUGS 603 was marked fixed (the herd now drinks near a crocodile hidden
   under the water) but the crocodile still cannot take one. Written down as **BUGS 640**; its fix is phase 0 (Part 6).
4. **Babies that never eat.** Otter pups and young catfish are kept from hunting; buffalo calves, impala fawns and
   warthog piglets play a grazing clip that eats nothing; hares eat nothing at any age; no baby ever suckles. Nothing in
   the mod starves (an animal's hunger only decides what it does), so this is about what you see, not deaths.
5. **Babies with no mother.** Otter pups follow whichever grown otter is nearest; leverets have nobody. (Lion cubs are
   mothered by every lioness: that one is real, a crèche, and stays.)
6. **Food nobody eats.** Fallen figs, doum nuts, natal plums, kei apples (Neon's card: "for warthogs and tortoises"),
   horned melons, the raisin bush (the impala's browsing is the bush plan's step 4, not built). The impala and warthog
   carcass poses exist but nothing can kill either animal.
7. **Things that do nothing yet.** The dragonfly female's egg dips leave nothing; the eagle's juvenile is "fed unseen";
   the locust's golden swarm coat is never drawn; a buffalo calf whose mother dies stands still forever.
8. **Two caps leave no room for babies.** The otter's spawning cap is 2 round a player (your number, 2026-11-22) and the
   python's is 2; the life kit breeds only while the group is under its cap, so a pair already fills it and no pup or
   hatchling could ever be born. A call for you (Part 5).
9. **Clips made but never played, clips owed.**
   - *Made, never played:* buffalo `horn_rub` (and the old single `graze`); lion `claws_out`, `face_submissive` and the
     four mood bodies (`mood_content`, `mood_fearful`, `mood_sleepy`, `mood_submissive`); impala `spar_lock` on its own,
     the impala and warthog carcasses; the warthog's four block moves and `caught_by_python`; the python's
     `constrict_in`, `constrict`, `constrict_out`; the eagle's `eat_tear`, `hop` and the hatchling's `flap`; the spider's
     `bite_lunge`, `dig_bulldoze` and the three `mouth_burst`s; the locust's swarm coat.
   - *On `neon/studio`, never brought over:* the python's `sleep_in`, `sleep`, `sleep_out`, `hunt_piglet_swallow`,
     `hunt_teen_swallow` and its two duets with warthogs (`python_eat_piglet`, `python_eat_warthog_teen`: the warthog
     plan says you bring them over); the sun beetle's remade wings (the prey plan's step 5). **2026-12-10: the python's
     five and both duets brought over (`claude/python-eats-warthogs`), the hunt planned in `docs/plans/python-hunt.md`;
     Neon's remake of its other 21 clips still waits there.**
   - *Owed by Neon:* the impala fawn's `hide`, the `suckle` duet, fawn block moves, the lying fix (BUGS 563); the
     warthog's nine burrow clips, its `rest_up` fix (BUGS 552) and the piglet's gaits; the lion's `scent_mark`,
     `roar_lying`, a cub `rest` tucked against a lioness, `drag`, trot and gallop turns, `feed` fitted to a calf; the
     buffalo carcass's bones; the bull shark's `beached_flop` (lies too high); the moth's `warm_up`. The eagle's old line
     on the board (brood, carrying, the juvenile coat) is all delivered and can come off.

---

## Part 2. Five shared pieces to build once (fewer rules)

Today the buffalo and the impala each have their own birth code and the impala fawn its own hiding code. Before eight more
animals get babies, five pieces go into the framework's life kit (`com.antcolonies.animal`), species-neutral, so every
animal after uses one rule and the desert and jungle animals can use them too:

- **A. Live birth.** The kit already has eggs (clutch blocks); it gets a second kind of care, `live_birth`: days carrying,
  litter size, and one species hook for where she gives birth (beside her herd, in a burrow, in a hidden spot, in the
  water). The room-to-breed rule stays as it is. The buffalo and impala move onto it with nothing changing in the game.
- **B. Mother and young.** Every young knows its mother (saved): it follows her, runs to her when scared, and an orphan
  joins the nearest grown female of its kind within 32 blocks; a tiny one with nobody lies still and is gone in a day.
  Otter pups, buffalo calves and leverets get a real mother; the buffalo calf stops standing still forever.
- **C. Nursing.** The young goes to its mother's teat spot (a spot table, as the lions' grip spots on the buffalo), she
  stands or lies still and both play a `suckle` duet; a young that nursed today is fed. One rule for the buffalo, impala,
  warthog, lion and hippo.
- **D. Hidden young.** The impala fawn's hiding made shared: a young lies hidden at a spot (tall grass, a bush, a den, a
  burrow's chamber, a hare's form), bolts only when something comes very near, and its mother comes back to it at set
  times. The impala fawn, leverets, newborn lion cubs, newborn piglets and the python's hatchlings.
- **E. Leaving home.** At a set age a young leaves to settle where its kind is missing (an empty tall tree for an eagle,
  an empty stretch of open savanna for a spider, a far patch for young male lions); with nowhere to go it walks away and
  is gone once nobody sees it. Eagle fledglings, young male lions, python hatchlings, spiderlings. This is also what
  makes the kept-for-good groups come back after a loss, without ever booming.

The hunters' side needs no new shared rule: each new prey for a hunter is a duet (two animals playing one move), made
offline first and checked, as the eagle's snatch and the spider's catches were.

---

## Part 3. Every animal

Each animal: its **babies** (how they are born, where they live, what they eat, what they grow into), the **behaviours** to
add, the **animations** (and who makes them: Neon made the hippo, otter, bull shark, buffalo, lions, impala, warthog,
python, eagle, spider, insects, bees and tortoise; Claude made the tilapia, catfish, crocodile, crab, snail, monitor,
barb, bullfrog, tadpole, distichodus and hare with its own tools), and the **bugs** to fix on the way.

### River

**Hippo: calves (the river's biggest gap)**
- *Born:* a cow with her pod's bull carries 5 days and gives birth alone in the water at the shallow end of the pool or
  in the reeds (real: cows leave the pod to calve and keep the calf apart for its first days). One calf; she brings it
  back to the pod after 2 days. Pods up to 5 within 48 blocks (today's pods are 1 to 3).
- *Lives:* pressed to her side; in deep water it climbs onto her back and rests there (real), riding along as the crab
  babies ride their mother. At night it follows at her heel on the grazing path.
- *Eats:* suckles under the water (real: ears and nostrils shut), the first shared nursing duet under water; from its
  third day it nibbles grass behind her on the lawn.
- *Grows into:* teen (the made teen look), then a cow or a bull; a grown young bull leaves for another pool (piece E).
- *Behaviours:* a cow with a calf charges a crocodile that comes near (today only bulls mind crocodiles; the design
  notes already say "harder with calves near"); with the crocodile fix, a crocodile can take a calf that strays.
- *Animations (Neon):* the calf model from the made look, its clips (idle, swim, float, ride on the back, suckle, walk,
  rest), calf block moves (its card says the calf gets none; Minecraft's own step will do until then).
- *Bugs:* 572 (stuck on a block's corner), 269 (hips in the bank), R9-18 (a pod splits when its pool dries).

**Nile monitor: its life-plan step 5 (designed 2026-11-18, never built)**
- *Born:* as the life plan says: males wrestle standing, chest to chest; the female digs into a living termite mound
  within 40 blocks (the termites seal it, their own rule) or else a sand bank, lays and leaves; 6 days later the
  hatchlings dig out.
- *Lives:* shy, in reeds and thick bushes by the water; at night up in a bush (real: young monitors keep to cover and
  climb; the crickets' bush climbing, made shared).
- *Eats:* crickets and locusts (the locust's first hunter), snails, crab babies, tadpoles and frog spawn.
- *Grows into:* the teen (bright bands dulling), then a grown male or female.
- *Behaviours:* raids crocodile nests while the mother is in the water and runs when she comes; once that is in, the
  "hatchlings as prey" idea waiting since 2026-11-23 comes with it (a monitor or catfish takes a crocodile hatchling that
  strays from the crèche, the mother charges).
- *Animations (Claude, `tools/monitor_models.py`):* the wrestling duet, `dig` (into a mound or nest), `eat_egg`, the
  hatchling and teen looks from the life viewer into the game, the hatchling's dig out.
- *Bugs:* 237 (tail up the face diving off a 2-high bank), 330 (stops before a step, half fixed), 479 (climb feet).

**Otter: a family with a den**
- *Born:* a pair; the female digs a holt, a small den in the bank above the waterline among roots or stones (real), and
  has 2 pups inside; they stay in 2 days.
- *Lives:* the holt and its stretch of bank. A swimming lesson (real, and the showpiece): the pups hang back at the
  edge, she carries one in by the scruff and lets it go in the shallows.
- *Eats:* she brings crabs and drops them on the bank for the pups (real), who eat with the grown `eat`; as teens they
  feel for crabs in the shallows themselves (today pups never hunt).
- *Grows into:* a grown otter that leaves the holt for its own stretch (piece E).
- *Behaviours:* every pup follows its own mother (piece B); what the otter plans already hold: begging for a fish,
  keep-away, the pup that turns tame when hand fed (the pet, your open call).
- *Animations (Neon):* crawl into and out of the holt, the scruff carry (her jaws' hold, the pup hanging limp), a pup
  hesitating at the edge, the begging and keep-away clips (never put on Neon's board).
- *Balance:* the cap of 2 (Part 1, finding 8).
- *Bugs:* 432, 523.

**Bull shark: pups in the river (my pick, fun first)**
- *Born:* not seen (real: bull sharks give birth in river mouths and their young grow up far up rivers). Pups spawn by
  themselves in the near and mid river, their own group, cap 2.
- *Lives:* the shallower channels the big sharks never use; *eats:* barbs and tilapia; *grows* slowly and drifts toward
  the coast; *eaten by* grown crocodiles (real), so the crocodile gets a new meal.
- *Animations:* Neon's clips drawn at 0.45 of the model (its card's size for pups). Neon: `beached_flop` lies too high.

**River barb: breeding (planned 2026-11-20 in `prey-fish-and-frogs.md` step 2)**
- *Born:* at dawn after rain a school scatters eggs over algae at the flooded edge; no care. *Lives:* the shallowest
  water and the reed feet. *Eats:* algae (looks only, as the grown). *Grows* in 3 days. *Eaten by* hatchling
  crocodiles, young catfish and the tilapia (eggs).
- *Animations (Claude):* the fry, female and breeding male made in `tools/barb_fry_models.py` and `barb_models.py` go in.

**Distichodus: breeding (its plan's "Later")**
- *Born:* rainy night, eggs scattered among flooded hippo grass. *Lives:* under hippo grass mats and in the reeds.
  *Eats:* algae and soft mat edges. *Look:* brighter orange young (its plan). *Eaten by* young catfish and the tilapia.
- *Animations (Claude):* a young paint in `tools/distichodus_models.py`; a `struggle` for when it is caught (today `flop`).

**River catfish: young that eat**
- Its young get food: they pick at remains and eggs and take tadpoles and barb fry (today they never hunt). Grown
  catfish take crab babies (their crab's own "not yet") and, with the monitor's step, crocodile hatchlings.

**River crab: the burrow (planned since 2026-11-19)**
- A hole in the bank at the waterline with broken snail shells piled outside (real); the berried female broods inside
  and the babies come out of the hole. Crab babies become food for young catfish and hatchling crocodiles (its design's
  "later").
- *Animations (Claude):* backing into the hole and coming out.

**Nile crocodile:** its babies are done. Left: the old giant (1 or 2 to a river system, planned 2026-11-18, its own
step); the prey fix for land animals (phase 0) and then taking impala, warthogs and buffalo calves at the water (phase 1);
hatchlings eating crickets and locusts at the bank. Bugs 243 and 256 (climbing, heads and tails in steps).

**Nile tilapia, river snail:** done. Small: crabs eat a straying fry; world eggs step 2 (tilapia nesting grounds and snail
clutches already there in new land, `docs/plans/world-eggs.md`).

**Bullfrog and tadpole:** done. Small: a froglet takes only flies, tadpoles and the smallest prey (today it can go for a
snail or crab its own size); grown frogs on land tongue-snap crickets and locusts at the pan's edge (real: they eat
insects). The made female look (v29) goes in.

**Fly clouds:** also on land (real): over carcasses, dung and buffalo at a wallow, so the dragonfly and frogs find them
away from the river too (its own plan's "later").

### Land

**African lion: the pride's life (its step 3, planned 2026-11-25)**
- *Born:* a lioness with her pride's male goes off with him for a day (real: mating pairs leave the pride), carries 4
  days, then leaves the pride to give birth alone in thick cover 30 to 60 blocks from the den: a woodland bush clump,
  a raisin bush clump, reeds or tall grass. 2 or 3 cubs.
- *Lives:* hidden in that den 3 days (piece D); she goes to drink and hunt and comes back; once she moves them to a new
  hiding spot, carrying each by the scruff (real, and a showpiece); then she brings them to the pride's den, where every
  lioness mothers them (today's crèche).
- *Eats:* suckles lying on her side with the cubs at her belly (piece C); from the pride den on, they eat last at kills
  as today.
- *Grows into:* the subadult (the made but unused `lion_cub_subadult` coat as the teen stage), then a lioness who stays
  or a young male who leaves with his brothers as nomads (piece E). A nomad male may take over a pride whose male is
  dead or old (your call on the cubs, Part 5).
- *Behaviours:* lions hunt impala (stalk, rush, a takedown duet) and warthogs, digging one out of its burrow (real);
  the male's `scent_mark`; roaring lying down. Pride size up to 12 within 64 blocks.
- *Animations (Neon):* a newborn look (the cub model at 0.6, my pick), the scruff carry (her jaws, the cub limp), the
  suckle duet, `scent_mark`, `roar_lying`, the cub tucked against a lioness, `drag`, the impala and warthog kill duets,
  digging at a burrow. Unused ones to play: `claws_out`, `face_submissive` and the mood bodies.
- *Bugs:* 385, 428, 467, 498, 529, R4-1.

**Cape buffalo: calves that live like calves**
- *Babies today:* born and growing (fine). *Eats:* they suckle (piece C), and teens crop grass as grown do.
- *Lives:* at the mother's side as today; when lions come the herd bunches with the calves inside (its hunt plan's idea);
  an orphan joins another cow (piece B).
- *Grows into:* a cow, or a bull; old bulls leave the herd to live as small groups of 2 or 3 by mud wallows (real: the
  "dagga boys", dagga meaning mud).
- *Behaviours:* wallowing at midday (its step 2), `horn_rub` on trees and termite mounds after (the clip is made), river
  herds, a crocodile taking a calf at the water.
- *Animations (Neon):* the suckle duet; the carcass's bones. Bugs 378 (calf's feet slide in a run), 466, 556, 617.

**Impala: hunted at last**
- *Babies today:* born at the midday rest, hidden a day, then with the herd (fine). *Eats:* suckles (piece C); teens graze.
- *Lives:* after the hidden day the fawns of a herd gather in a nursery group that plays, races and pronks together
  (real).
- *Behaviours:* its step 4, the hunters: lionesses on a fawn or straggler, the eagle on a hidden fawn, the python on a
  fawn or ewe at the water, the crocodile at the drink; the carcass (the made pose) as remains. Browsing the raisin bush
  (the bush plan's step 4).
- *Animations (Neon, owed):* `hide`, the `suckle` duet, fawn block moves, the lying fix (BUGS 563).

**Warthog: born in the burrow (its step 3)**
- *Born:* a boar visits the sows at their burrow (its plan); she carries 5 days and gives birth in the chamber, lined
  with grass (real); 2 to 4 piglets stay inside their first 2 days (real: weeks), she going out to graze and back.
- *Lives:* the burrow, then out with her as today; two sows may share a family group (real).
- *Eats:* suckle (piece C), then grazing; and fallen fruit: warthogs root about under kei apple bushes and fig trees for
  fallen fruit (real), the first eaters of those foods.
- *Grows into:* daughters stay near their mother, young males leave (real) (piece E).
- *Behaviours:* burrow part D (breaking in, digging a new burrow), rubbing on termite mounds and trees after a wallow (its
  plan), its hunters: the python on a piglet (Neon's duet, waiting on `neon/studio`), the eagle on a piglet, lions on
  grown ones and digging them out.
- *Animations:* Neon owes the nine burrow clips, the `rest_up` fix, the piglet's gaits; the made block moves get switched
  on (the shared step rider already carries the buffalo and lions); a suckle duet.
- *Bugs:* 552, 553, 574.

**Scrub hare: leverets in the grass (its plan's "Later")**
- *Born:* on a night a buck chases a doe; she boxes him off standing on her hind legs if she is not ready (real, the
  famous boxing); she carries 2 days and gives birth in a form under a bush to 1 to 3 leverets, furred and eyes open
  (real), each then lying alone in its own form within 5 blocks (piece D).
- *Lives and eats:* the leverets sit tight all day; at dusk they gather at the birth spot and she nurses them a minute,
  then leaves (real: hares nurse once a day); from their teen days they graze.
- *Behaviours:* grazing crops grass (today it eats nothing); hunted by the eagle and the python.
- *Animations (Claude, `tools/scrub_hare_models.py`):* the boxing duet, the chase, nursing, and the clips the hare
  session listed (hind-feet landing, jinks, sitting up tall, a scratch). Bugs 510, 511.

### Python, eagle and bees

**Rock python: prey first, then eggs**
- *Prey (its plan's "Later"):* from its ambush spots it takes a warthog piglet (Neon's duet), a hare passing by, an
  impala fawn or ewe at the water, a bullfrog: strike, constrict (the made, never played clips), swallow (Neon's clips on
  `neon/studio`). After a big meal it lies up a day in shade with a swollen middle and yawns (`gape_yawn`, now played
  only on waking).
- *Born:* a female lays 6 to 10 eggs in a dead termite mound's hollow or an empty warthog burrow's chamber (real) and
  coils round them (the basking coil); they hatch after 6 days.
- *Lives:* the hatchlings (1.2 blocks, my pick) bask by the hole by day and go back in to their mother at night for 2
  days (real: rock python mothers keep their hatchlings warm at the nest for a couple of weeks), then leave (piece E).
- *Eats:* crickets, locusts, froglets, tadpoles at the edge.
- *Eaten by:* the martial eagle (real: it takes snakes), the monitor, crocodiles at the water.
- *Animations:* the coil on eggs (the basking coil should fit), the hatchlings at the hole; Neon's python clips and duets
  brought over. Bugs 559 and 568 are test flakes only.

**Martial eagle: more prey, young that stay**
- *Prey:* a warthog piglet, a hidden impala fawn, a young monitor and python hatchlings, each its own snatch duet like
  the hare's (real: its usual prey). More prey is also the real cure for BUGS 538 (eagles hardly ever hunt).
- *The juvenile:* its 3 days round the tree it begs from its parents and the male drops a hare at the nest for it (real:
  juveniles beg for months), instead of being "fed unseen". Then it leaves to settle at an empty tall tree in big
  savanna with no eagle near (piece E): a land whose eagle was killed gets one back.
- *Chick:* never starves (nothing does); left as is.
- *Animations (Neon):* a begging juvenile on the grown model; the new snatch duets. Claude: play `hop` along the crown,
  `eat_tear` at a kill on the ground after `mantle_feed`, the hatchling's own `flap`.
- *Bugs:* 538, 539, 522, 513 (half fixed), round 13's findings.

**Honey bees: the brood you can see**
- When a hollow is opened or a comb cut, its middle shows capped brood and larvae and its top the honey (real comb: a
  honey arch over the brood); shears cutting the brood part angers the hive and gives no honey. Paint, cheap.
- A swarm's cluster holds its queen (the shared queen mob, shown on the cluster when a player is near).
- *Eaten by:* the dragonfly takes a bee near a hive now and then (its notes' "later"; the clips exist).

### Spider and insects

**King baboon spider: it comes back**
- *Born:* on a rainy night a grown male leaves his burrow to wander; at a female's burrow he taps the silk (the made
  tap), she comes up, they mate; he leaves, or one time in 4 she eats him (your call). 6 days later an egg sac lies in
  her chamber; 4 days on, 4 to 8 spiderlings come up out of the hole one evening.
- *Lives:* the spiderlings walk off 5 to 20 blocks and each digs a tiny burrow of its own (the dig on its 45 clips, at
  their size; BUGS 591 is the sizes' fault), only where no spider lives near (piece E); the rest wander off and are gone.
  So a killed spider's land gets one back.
- *Eats:* spiderlings sit at their mouth and lunge at things too small to draw (`mouth_lunge`, looks only, my pick: no
  catch duet fits their size).
- *Behaviours:* the dig's life (part D: a spider with no burrow digs one at dusk), the silk bands (part C), catches for
  the locust and rhinoceros beetle (each a duet); play the made `bite_lunge`, `dig_bulldoze` and the `mouth_burst`s
  for their reasons.
- *Animations:* the egg sac (Neon or Claude), the male's tap from the made one.
- *Bugs:* 591, 580, 585, 592.

**Death's-head hawk moth: the caterpillar (planned in `lilies-and-moth.md`)**
- *Born:* a female lays on a Sodom apple at night; the caterpillar (green with slanting stripes and a tail horn, real)
  eats the plant's leaves (it shows bites), clicks when touched (real), grows 4 days, then digs into the soil beside it
  to pupate (a pupa block in the soil, 3 days) and a moth comes up at dusk.
- *Eaten by:* the monitor's young, bullfrogs on land.
- *Animations (Neon):* the caterpillar model and clips (crawl, eat, rear up and click, dig in); `warm_up` still owed.
- *Bugs:* 639 (its fix waits for your yes).

**Dragonfly: nymphs in the water**
- *Born:* her egg dips now lay an unseen clutch; 2 days on a nymph lives on the bed of the pan among the reeds and lotus
  pads, ambushing tadpoles and barb fry with its shooting jaw (real).
- *Eaten by:* tilapia, catfish and bullfrogs.
- *Grows into:* after 4 days it climbs a reed or lotus stem at dawn, splits its skin and comes out, pumping up its wings
  (real, the showpiece), leaving the empty skin on the stem for a few days. Only where no dragonfly is near, so it stays
  your rare solo hunter (your call).
- *Animations (Neon):* the nymph and its strike, the emergence, the empty skin.

**Rhinoceros beetle: grubs in rotting wood**
- Breaking rotting wood (or a dead doum palm: real, they breed in dead palms) sometimes shows a fat white grub that
  burrows back in; monitors dig grubs out of rotting logs (real). The spider gets a catch for the grown beetle.
- *Animations (Neon):* the grub (crawl, curl).

**Sun beetle:** grubs are unseen (real: in compost and dung); the grown beetles come to fallen figs, kei apples and
raisins (real: flower chafers love ripe fruit) and to the raisin bush's fruit (its step 5). Neon's remade wings go in
(the prey plan's step 5).

**Savanna locust:** hoppers (wingless young that only jump, real) come as a share of its spawns; hunters at last: the
monitor's young, frogs at the edge, the spider (a catch), python hatchlings. The golden swarm stays an idea, asked first.

**Armored ground cricket:** a share of its spawns are nymphs (the grown model small); crickets eat a dead cricket (real:
they are cannibals), cheap and fun; the stones and boulders plan (its day home) stays its own plan.

**Picasso shield bug:** nymph clusters on one plant (I believe shield bug nymphs crowd together like this), a share of its
spawns; needs a nymph model (Neon); the lowest of these.

### Not in the game yet

**Leopard tortoise** (Neon's model and 12 clips approved 2026-11-22, `docs/handoff/leopard_tortoise.md`; **in the game
since 2026-12-10, without its eggs**, `docs/plans/leopard-tortoise-game.md`): into the game as its own step: grazing, basking, drinking, the shell fortress against a hunter or a hit; its own spawning group, the
spawning check list. *Babies:* a female digs a hole with her hind legs in the rains and lays (real); hatchlings come up 8
days later, tiny, and hide in grass; they and the grown eat grass, flowers and fallen fruit (kei apples, figs), and now
and then gnaw an old bone (real: tortoises do it for their shells). *Eaten by:* the eagle (hatchlings).

---

## Part 4. Balance (the game balancer's check)

- **Births never go past today's numbers.** Every kind breeds only while fewer than its local limit live near (the kit's
  rule); lions up to 12 a pride, warthog families up to 8, hippo pods 5, hares and the rest by their life files.
- **Hunters before births.** A herd breeding with nothing hunting it just fills its limit and stops; births only show
  when something takes animals away. So the hunters come first in the order below.
- **Every baby is a real mob.** The soak at the end of each phase counts them, ticks and frames: a pride with cubs, a
  warthog burrow with piglets, a hippo pod with a calf, near a player all at once.
- **The two caps** (otter 2, python 2) leave no room for babies: your call.
- **What each new prey does to the hunter:** the python and eagle hunting more means fewer hares and piglets near a player;
  births refill them; the soak checks it levels off.

---

## Part 5. What you need to do

**Your calls** (I will ask one or two at a time as each step comes; nothing needed now):
1. The hippo calf and teen looks (made 2026-11-21 in the life viewer, `python tools/model_viewer.py life`): needed before
   hippo calves.
2. The otter's and python's caps of 2 leave no room for babies. My pick: babies count toward the local limit but not the
   spawning cap until they are grown, so a pair can raise young and the young then leave or are eaten.
3. Lion takeovers: in real prides a new male kills the old male's cubs. My pick: leave it out (fun first); he just takes
   over.
4. A female spider eating the male after mating, one time in 4: in or out? My pick: in, it is rare and very spider.
5. Dragonfly nymphs: one only ever becomes a dragonfly where none is near, so it stays a rare solo hunter. OK?
6. The otter pet (open since 2026-11-22: how taming starts).
7. Bring Neon's python clips and duets over from `neon/studio` (the warthog plan says you bring them).
8. BUGS 639's moth fix (waiting for your yes).

**For Neon** (I put each on the board when its step comes): hippo calf and its clips; the suckle duets (buffalo, impala,
warthog, lion, hippo); the impala fawn's `hide` and block moves, the lying fix; the warthog's burrow clips, `rest_up`,
piglet gaits; the lion's newborn, scruff carry, `scent_mark`, `roar_lying`, tucked cub, `drag`, the impala and warthog
kills; the otter's holt moves, scruff carry, begging and keep-away; a begging juvenile eagle and its new snatch duets; the
python's egg coil if the bask does not fit; the dragonfly nymph and emergence; the moth caterpillar and `warm_up`; the
rhinoceros beetle grub; the shield bug nymph; the spider's egg sac; the bull shark's `beached_flop`.

**Claude's own makers:** the monitor's wrestle, dig and young; the barb's fry and sexes; the distichodus's young paint and
`struggle`; the crab's burrow moves; the hare's boxing, nursing and new clips; the bullfrog's female look.

---

## Part 6. The order (my pick; you choose)

Each phase is several steps, each built, tested, committed and pushed; a full run every 3 steps; a soak at the end of each
phase. Films wait for your say-so (the rule), so each step says which scenes wait.

0. **Now:** the crocodile's prey bug (BUGS 640, its own linked session on your go); the stale notes the check found (below) cleaned in passing.
1. **Hunters get prey** (the food chain first): the crocodile at the drink (impala, warthogs, buffalo calves); the python's
   prey and constriction; lions on impala and warthogs; the eagle on piglets and fawns; frogs and young monitors on
   insects; the spider's new catches; warthogs and sun beetles at fallen fruit.
2. **The five shared pieces** (A to E); nothing changes in the game but the buffalo and impala moved onto them.
3. **Births where groups can never come back:** lions (step 3), warthogs (step 3), hippo calves.
4. **Babies that eat and have mothers:** nursing for all, the buffalo calf's life and the dagga boys, the impala nursery,
   the otter family and holt, the hare's leverets and boxing.
5. **The river's last young:** the monitor's step 5 (with hatchlings as prey), barb and distichodus breeding, the crab's
   burrow, young catfish that eat, bull shark pups, world eggs steps 2 and 3.
6. **The python's eggs, the eagle's juvenile and fledglings that settle.**
7. **The small creatures' young:** the moth's caterpillar, dragonfly nymphs, the spider's mating and spiderlings,
   rhinoceros grubs, cricket and locust young, cricket cannibalism.
8. **The leopard tortoise into the game** (done 2026-12-10), then its eggs.

## Stale notes the check found (to fix in passing)
- `docs/LIVING-THINGS.md`: the spider's burrow, hunt and new-land burrows still "PLANNED" (built); the warthog's "the
  burrow comes in step 2" (built, parts A to C); the hippo's paths, lawns and bank rests still planned (built); the
  `animal_life/buffalo.json` note's "until Neon's calf model" (it is in).
- Class notes: `OtterEntity` (says hunting and play are not built), `BuffaloEntity` ("not yet: calves, block moves"),
  `WarthogEntity` (burrows not built).
- `docs/plans/warthog-game.md`'s heading "nothing built yet"; `docs/plans/fly-clouds.md` (cap 6, landed flies "not yet");
  `docs/plans/world-eggs.md`'s bullfrog row ("tadpoles not built yet"); `docs/DESIGN.md` on the barb's spawning (not
  built), the catfish eating bullfrogs (dropped) and the bullfrog's cap (12, now 4).
- `docs/HANDOFF.md`: the eagle's request line (delivered).
