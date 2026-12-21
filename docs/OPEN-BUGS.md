# Bugs left

Every bug still left in one list: the ones in the game graded by how much they hurt play, then the calls
waiting for you, the code review's findings that work behind the scenes, and the faults in the tools.
**The build writes this file (`python tools/open_bugs.py`); never edit it by hand.** A plain number (**306**) is an entry in
`docs/BUGS.md`; an R number (**R6-20**) is a code review finding, in full in `docs/reviews/full/` (search
for the number there).

| Part | Left |
|---|---|
| In the game: A, it breaks play | 4 |
| In the game: B, it looks or plays wrong | 50 |
| In the game: C, small or rare | 179 |
| Waiting for your call | 26 |
| Behind the scenes (code review) | 222 |
| Tool faults | 18 |

## A: it breaks play (4)

Something a player meets goes wrong in a way that matters: a crash, a freeze, a system that does not do its job.

- **306** The raids were rewritten from scratch (2026-11-24) and three long unattended runs are done: every raid ends, none hangs or crashes, and since the fix of the tail left behind (BUGS 450) the raiding colonies bring home enough to hold their size (151 termites in the last run, 23 and 57 before). Still to do: you watch raids in-game; the smaller raid bugs left are on this list.
- **R20-1** Hyenas are eating a carcass, or walking to one. The player walks up to them (7 blocks for one or two hyenas, 3.5 for a clan of three or more), or a lion comes near a lone hyena at a carcass. The world crashes ("Ticking entity") on the very next tick. Hitting a hyena at its meal does it about every other time.
- **R20-2** A cheetah wandering across a stream, or ending a run in one, stops at the first wet step and stays there, bobbing on the spot day and night, never hunting, resting or drinking again.
- **R20-3** In a world on day 30 the owner types `/time set day`. Young trees stay the size they are, grown ones never age, die, or drop branches and sticks (termite food, the eagles' nest sticks), until the world's day number has passed 30 again. Someone who types `/time set day` each evening instead of sleeping keeps the world on day 0, and there no tree ever grows at all. Nothing in the game says so.

## B: it looks or plays wrong (50)

A player will likely see it, and the game goes on.

- **176** A hurt ant carried down a wall (the way into every Matabele nest) sticks straight out from its carrier's head instead of lying along the wall.
- **183** Minecraft's own, not the mod's: flying fast over new land, the game can freeze 8 to 13 seconds near a trial chamber.
- **237** A Nile monitor diving off a bank 2 blocks high: its tail stands straight up the bank's face for about a second.
- **253** The bullfrog's walk no longer flickers in between hops, and the foot jumps at its hops are gone; its hind feet still dip into the ground for a moment as it settles after each hop (the hop ends before its clip's landing; two fixes tried, a choice for you). *(half fixed)*
- **256** Crocodiles of every size draw their tails and heads up to half a block inside a step or bank they cross; it shows most on the young, whose tails are short. It needs the crocodile's own step moves (not done).
- **361** Matabele that chase termites into the termites' holes can be left with no way back: a major walled in by the termites bites its way out, and now so do raiders whose only way out a termite soldier holds; still, a raider now and then stands half a minute in a termite gallery with "no route" back. *(half fixed)* *(half fixed)*
- **378** A buffalo calf's feet slide when it runs with the herd.
- **491** In a soak a full termite mound beside a Matabele nest whose raids worked lost half its workers in three days; whether the termites should hold up better is a balance call.
- **497** A Matabele colony with one termite mound in reach can give up its only raid spot after two empty raids and starve; seen once in four colonies in the soak of the combined fixes.
- **510** A scrub hare's feet slide a little on the ground while it hops or runs, and its hind feet dip into the ground for a moment as it sets off.
- **563** Lying down, getting up and dying, the impala's hooves sink a quarter block into the ground; a fawn lying down has its front legs in the ground.
- **572** A hippo walking round the corner of a block on land can get stuck on the corner.
- **591** A big spider's legs poke into its burrow's walls on the way down and up; a small one's barely touch them.
- **639** Moths only reach tree holes about 40 blocks away in woodland (trees block their flight), so most rest on bark though a hole is free farther off.
- **643** pythons in the world almost never hunt: young warthogs out of the burrow are always too big for the python's swallowing animation.
- **R4-18** A busy river costs frames: about 6.5 ms a frame for 103 river animals in view (it was 13.3). *(half fixed)*
- **R5-7** A short hitch as each mound of new land appears while exploring, worst for big living mounds and for old dead ones; one can go in every half second while places wait. *(half fixed)*
- **R5-68** The same raid on the same colony is a hard fight unwatched (60% of the soldiers answer, up to 12, a quarter of them taken) and a light one watched (the one to three soldiers at the spot). (What the termites remember of it is the same now, watched or not.) *(half fixed)*
- **R5-73** Colonies far from the player fill up and reach the cap of 200 however bare their land, while the colony the player watches is held by its real grass and wood; after a long absence the far colonies are the big ones.
- **R12-94** At the start of a sharp turn her planted paws skid briefly, typically about 0.7 px a tick (up to 1.5, about 3 px in all).
- **R12-96** On a gentle bend the lioness's tail swings round from its root far harder than when she walks a sharp turn clip (about 127 degrees off the trunk against the clips' 74 at the tightest).
- **R20-4** On the gold plains, often a pair or trio of cheetahs where the plan says one. On the deadwood flats, a crowd of up to about 20 hyenas in one place, where the plan says 3 to 5 grown and up to 2 cubs. They then stay as long as a player is near.
- **R20-5** Fence in, pit or carry off by boat the leading female, or let her lie on a ledge or island the others cannot get to: the rest of the clan press at the nearest point, never lie down, patrol or drink, and the game slows for as long as it lasts.
- **R20-6** (a) A pride pulls down a grown buffalo. When it dies the lionesses do not stand up: they keep clamping or pressing down on thin air, and then slide to the carcass in that pose until they lie down to eat. (b) You shoot the buffalo they are holding (or it dies in deep water): no carcass is theirs, and each lioness then stands rearing or crouched in her hold for the rest of the night: no walk, no drink, no roar. (c) You hit a lioness while she holds a buffalo: she lets go, turns to you, and never strikes; afterwards she is stuck as in (b).
- **R20-7** A pride near you hunts every couple of days. The buffalo's bull and the calf's mother toss a lioness now and then. Each toss stays on her for good: after about six in her whole life she drops dead, however long ago the others were and however well she has eaten. Lions do not breed yet and are only laid in new land, so a pride you leave living beside you loses its lionesses one by one, and with the last of them it never hunts again. A lion you once hit is as weak a month later, and only a healing potion helps it.
- **R20-8** Lead a buffalo away to a pen at your base. Once its pan is far enough away not to be loaded, it never grazes, drinks or lies down again, day or night. It still warns, charges and runs. A smaller form: fenced in near its pan, it stands for the rest of that part of the day.
- **R20-9** You come at a herd from the land side, with a river behind it. The herd scatters, then gathers again in the open water: all of them bobbing, looking back for 20 seconds, then "grazing" on the water with heads down. If the bank is more than 6 blocks off they stay until the next drink (10:30), the night, or a new fright. That can be several minutes, in crocodile water. This is the half of R14-2 that its fix did not reach.
- **R20-10** You lead a few impala home and pen them more than 48 blocks from where they came from: every morning and afternoon the leader pushes along the side of the pen that faces its old home, and none of them settles to graze. It also happens in a pen built round a herd where it lives: each young ram, once a teen, takes a bachelor herd up to 160 blocks away as his home and spends his life at the fence.
- **R20-11** Go down the hole at night (you have to crouch in the tunnel, so the sow never notices you), or dig down into the chamber, and hit them. No warthog wakes, runs or turns its tusks. You can kill the whole family one after another in their beds. By day the same goes for a family hiding after a flight.
- **R20-12** A week or so after you find a new family, its sow sleeps out on the grass at night while one of her grown children lies in the burrow. If that one is a son, no boar comes to the family any more, though the sow is alive and well.
- **R20-13** Pen a leopard tortoise in with tall grass or a bush right outside the fence. At dusk it walks up to the fence and goes on walking on the spot all night instead of pulling into its shell. The same happens at midday with a tree's shade just outside, and from 15:00 to 18:30 with water just outside. The same again next day.
- **R20-14** Shoot a piglet dead with a full-drawn arrow from 15 blocks: its mother and the others graze on beside the body. Kill one with an iron sword: the sow never turns her tusks on you, she only runs because you stand near.
- **R20-15** Hit a python that lies basking, in its shade coil, or asleep after a meal. The whole snake goes from a coil to a straight line in about half a second (its head comes out 2.5 to 5.5 blocks away, by its size) and is off. It should unwind first with its uncoiling clip, which lasts 2 seconds. When it is only pressed, not hit, it does unwind properly.
- **R20-16** Stand on a roof, a cliff or in a tree up to about 14 blocks over a python, fly over it in creative, or mine under it: it rears up and hisses at you as if you stood beside it, and after 10 seconds it leaves its rest and flees. Right above or below its coil it retreats almost at once. Beside a base with a cellar or a mine it gets no rest and its evening hunt is broken off.
- **R20-17** Even where the ground is flat enough, the family often comes home another way and walks past out of reach.
- **R20-18** You chop the log or limb over a hanging hive (or a piston or a blast takes it, or its tree falls). The comb pops, its bees fly up and are gone, and the colony is dead. Hitting the comb itself brings out up to 120 angry bees, so chopping one block higher is the safe way to be rid of any hanging hive. When a tree falls, a hive in its trunk sends its bees off as a swarm to a new home; one hanging from its bough simply dies.
- **R20-19** Fight a spider at its hole, the usual way to kill one. After the killing blow its body, already playing its death clip, keeps swinging round to face you or slides up out of the hole onto the rim, and it goes on rasping. Standing right at the hole without creative mode, you can also be struck and poisoned by the dead spider. It then disappears.
- **R20-20** Break the top block of a spider's burrow. The spider comes out (as the new fix wants) and lives on without one. But at night it climbs down into the hole you left and stands there; it never crouches in ambush, and the first insect it catches it holds in its jaws without end, hunting no more, until something scares it. Break the block under it too, as anyone digging the burrow out does, and it walks into the two-deep pit that same night and cannot get out again.
- **R20-21** Put a block on the silk on the side away from the chamber (one of the eight squares round the hole; you cannot see which). At 19:00 the spider climbs out into the inside of that block and is hurt; afterwards it climbs on top of the block and stands there day and night. Dig that square out instead and it stands down in the dent. Its burrow is whole and empty beside it. What it catches out there it carries without end.
- **R20-22** By a broad river on a rainy night, moths that wander out over the water stop there one by one and hover on the spot for the whole rain. One that is out over open water at 4:30 in the morning, with no tree near, hovers there all day. The plan says it rests on the nearest perch in rain and goes to a roost at dawn.
- **R20-23** The player chops through the foot of a grown acacia. It creaks 2 seconds and swings over for 3, away from him. The moment it lands he dies (15 hearts of damage without armour) if he still stands on one of the low root steps round the trunk or in the notch he chopped, though nothing fell on him. An animal resting on the root steps dies the same way.
- **R20-24** The player saws the trunk of an umbrella thorn, camel thorn or baobab right through at the height of his eyes, one block above the ground, and leaves the lowest layer. Trunk and crown stay in the air, and stay there for days. The shepherd's tree, fig, corkwood, river trees, leadwood and mopane do fall when cut at any height, so it looks like a mistake.
- **R20-25** The player chops through a camel thorn or umbrella thorn to get wood. The few trunk blocks he chops out of the foot give camel thorn or umbrella thorn logs. Then the tree falls, and the whole log, all the rest of its wood, gives "Bleached Log" and "Peeling Bleached Log". Put in a crafting table they make nothing. They burn in a furnace and make charcoal, no more. The same for every dead acacia of new land.
- **R20-26** A bare dead thorn, one covered in mud, or a baobab fallen into a heap stands there as a full green tree after `/time set day`. A bare one can do it before the player's eyes; the others when nobody looks. It is still "dead" in the book, so it does not grow, and when the old day number comes round again it loses its leaves a second time.
- **R20-27** The owner types `/time set day` each evening, or `/time set 9000` three times to watch the eagle. The first time the eagle hunts, the python lies in wait, the lions hunt at dusk, the warthogs wallow. After that, none of them ever does it again, also after quitting and coming back, until the day number is another one.
- **R20-28** The player puts a lead on a gemsbok, tortoise, otter, cheetah, hare, vulture, crocodile and so on, ties it to a fence at home and goes off. Beyond 128 blocks it is gone at once; between 96 and 128 blocks (64 for the insects) it goes within a minute or so. Only the knot is left on the fence. A cow or a horse stays. (A name tag does keep it.)
- **R20-29** Put a fence between a sow and her piglets (or an impala ewe and her fawn), or let one drop into a hole two deep, or put the mother in a boat. The young one walks to the nearest point and stands there, day and night; it never grazes or lies down while she is in reach of its search (48 blocks piglet, 64 fawn). Each such young one asks for a full route search every second tick, and a sow's whole litter does it together.
- **R20-30** Lead one gemsbok into a pen, or fence off a piece of the plain: the one whose herd stands more than 10 blocks beyond the fence (a calf 5) stands at the fence for as long as they are within 32 blocks. No tick cost worth naming (one search a second).
- **R20-31** A player who pens one sow sees the wild boar stand at the fence from about 14:00 until dusk, every day, neither grazing nor drinking.
- **R20-32** Nothing to see by itself: a slower game for as long as an animal stands at a fence. Worst when several do at once: a cheetah after your penned impala (1024 squares, 20 times a second, for up to a minute and a half), a clan of hyenas at a carcass behind a wall (896 each, 45 s), a sow's litter (finding 1).

## C: small or rare (179)

Hard to notice, or it needs an unusual case.

- **243** No crocodile can climb out onto a bank a full block above the water (the mod's own rivers have banks level with the water, so it is rare).
- **250** The river snail flickers between crawling and standing as it goes.
- **254** Small looks on the catfish, barb, crab and snail: the crab's planted feet skate as it walks sideways, and a few smaller ones.
- **269** A hippo walking from a level bank into deep water: its hips show inside the bank for a moment.
- **308** Small faults on the Matabele minor's body: a leg pops at the change to the fast walk, the head jumps at the top of a climb, the body dips into the roof going onto a ceiling.
- **330** A monitor can stop in front of a step for a moment when its climb is cut on its first tick (the main cause is fixed). *(half fixed)*
- **342** Giant trees in land made just before the game crashes (not a normal quit) stay frozen for good (a normal quit is fixed). *(half fixed)*
- **357** Wound care takes twice as long as the species file says: a 30-second care round takes a minute (still within real Megaponera times).
- **358** In a dead mound that keeps wearing down, the Matabele nest's entrance stays where it was, up to 5 blocks up in the air; nothing seen to break yet.
- **359** Matabele coming home rest (and are tended) at the edge of their first room instead of spreading through it.
- **385** A lioness holding or eating prey has a back paw 1 to 2 pixels into the grass.
- **426** Some ant and termite clips push feet or antennae under the floor: grooming, a bite, the termites' peek and their paralysed fall (some may be meant).
- **427** The bullfrog's feet no longer whip round when it climbs out of the water, stops to float or swims on; the one whole turn its hind foot really makes is now in its dive into the water (a quick roll of the foot) and in letting go of a female in the water. *(half fixed)*
- **428** A few animal loops jump back at the end of each round (crocodile eating, crab cracking, a barb, a distichodus), and some feet hang in the air (bullfrog, hippo, lion and lioness clips).
- **432** When the game lags, an otter's block move can show late and then jump forward (it mends itself within a second).
- **453** After some attacks the raid waits 30 seconds for stung termite soldiers nobody can reach, and a rescuer can chase a hurt ant that is already walking home.
- **461** A raid that was on its way out when you left the game starts from the nest again when you come back, usually runs out of time and walks home without reaching the termites.
- **462** Walk away from a raid in the middle of its attack and the attack can last half a minute longer than its limit before the ants turn home.
- **466** When lions let a buffalo go, its tail and ears snap to a new place in a moment as it starts to get up.
- **467** At a kill, lions feeding side by side push legs and manes a little into each other, and the full ones lying nearby can lie into a feeder's tail.
- **479** The Nile monitor's climb up and down a block shuffles its feet along the ground and lets them slide while it pushes itself up; seen in the new offline video, for the animation rework.
- **492** A termite alarm test never starts because no forager walks out to its bush any more; likely the newer rule of how far termites forage, so the test needs its bush nearer.
- **498** When a walking lioness lies down, one back toe can flick for a moment as the walk blends into the lying pose.
- **511** A scrub hare's nose can poke a little into a wall or the face of a step it runs up.
- **513** An eagle killed while flying still loses its open wings in a blink as it falls (its takeoff and landing are fixed). *(half fixed)*
- **522** An eagle landing on the open ground (no tree) skids a little as its feet touch down.
- **523** Two otters meeting in shallow water often start their play with the old rearing instead of the new sparring move; the sparring comes in a later round.
- **529** A lioness turning sharply round a post or trunk can brush it and her paws slide for a moment.
- **548** Now and then a termite soldier stands still outside by day for a few minutes, unable to find its way home from open ground.
- **552** A warthog getting up from lying sinks its hind legs into the ground for half a second.
- **553** A running warthog's head dips into a block for a moment as it jumps up a step.
- **556** After stepping down a block a buffalo's or lioness's tail tip goes into the block behind it for a moment.
- **574** A warthog test sometimes finds a newborn piglet drawn a little too big; not yet known whether the game or the test is at fault.
- **580** A small or big spider jumps slightly at the end of its cricket catch, as it starts to carry it. Its approved size is clean.
- **585** For a split second as the spider dives into its burrow, its front legs dip into the earth round the hole.
- **592** For a split second one leg of the digging spider flicks to its other bend, on its first way down and a couple of the later climbs up.
- **617** A buffalo walking round the end of a wall pokes its head and horns into the wall for about a second.
- **621** a dragonfly chasing a rival sometimes stops short in a single tick (a jerk); the test catches it 2 runs in 3.
- **635** In raids, four or five ants sometimes go for the same termite where at most three should; now seen in three tests.
- **651** the water bug's feet shuffle along the ground when it crawls on land; a small looks fault in its crawl animation, asked of Neon.
- **684** The log fills with "Tried to load a block entity for block antcolonies:camel_thorn_trunk ... but failed" while new land is made
- **690** Where the boughs of two trees cross, new land is probably short of a block of wood now and then
- **691** A male dragonfly stops dead at the end of a chase
- **692** A python hit in the middle of its meal now and then lies down again instead of fleeing
- **R3-10** Big fights cost the server more than they need: a fighter with no foe near still looks round once a second. *(half fixed)*
- **R3-30** Some ants lose one try (a short pause) when they set off to go in, wait at the nest or follow the queen. *(half fixed)*
- **R4-13** Fly clouds go silent after F3+T or a new sound device, until you walk 48 blocks away and back.
- **R4-27** The termite queen's walk and turn lose their body bob.
- **R4-28** After F3+T the monitor's tail rest pose and the otter's faces stay as they were.
- **R4-30** Coming within 48 or 64 blocks of a crocodile or monitor, its whole pose snaps into place in one frame.
- **R5-10** Part of the tick time beside a big mound with many real workers, most by day. Not measured.
- **R5-12** Rarely, a stray channel through the mound; a termite crawling in it by day may be sent home as if it were outside.
- **R5-15** A small stutter on coming back to a big mound after a long time away. Not measured.
- **R5-16** A colony founded and grown far from the player keeps the founding queen's 10 eggs a day instead of reaching 80; far colonies grow more slowly than watched ones, by days.
- **R5-18** A live king in the royal chamber of a mound whose colony has died, for good; if a queen with no king is ever within 32 blocks he walks over and joins her.
- **R5-25** Rarely, an ant or small animal standing at a dead mound's foot is suddenly inside a block of soil and takes "stuck in a wall" damage; the likeliest victims are Matabele ants living in a mound that died less than about 14 days before.
- **R5-27** Today only with a spawn egg: a queen put beside a living mound, or on a mound that died a week ago, and the two fight over the same cells, block out, block in; on the dead mound the new colony's first comb turns black.
- **R5-71** A player running about on the mound while a raid breaks into a gallery 10 blocks off: the soldiers stand at the mound drumming and the breach gets only the soldiers that had heard nothing yet.
- **R5-72** A lag spike while a trouble lasts, only when soldiers that heard cannot reach it (a minor outside at night with the holes shut). Not measured.
- **R5-74** A little food from nothing where two colonies' ranges meet (mounds 42 to 82 blocks apart, each foraging out to about 56).
- **R5-76** Over many days a colony that eats many fallen branches stops spreading its galleries though its web is far shorter than its workers allow.
- **R5-77** After a Matabele raid near the galleries the termites' web stops growing everywhere for days, not only toward the raid.
- **R5-78** Two colonies' galleries joined by a piece out to a log lying between them, or a new gallery dug straight across the place a raid just hit; the upkeep never walls the joined piece off while its food lasts.
- **R5-79** A steady cost by day beside a big colony, growing with the web and the number of real builders. Not measured.
- **R5-81** Standing 70 to 120 blocks from a mound, its holes left open from the last night stay open by day, day after day; on coming within 64 blocks by day a row of workers plugs holes in front of the player, and by night tonight's holes are bitten open as the player walks up.
- **R5-83** Part of the tick time beside a termite colony, more while a trouble lasts. Not measured.
- **R5-84** Rarely, a termite put back inside a block a player placed in a gallery where a hidden termite "was"; it suffocates or walks out oddly.
- **R5-88** Over the first weeks the grazed band round a colony loses its tall dry grass; only short tufts come back.
- **R6-4** A termite soldier clamped on a raider's leg vanishes when its mound is far from every player.
- **R6-9** A shut-in Matabele with a termite soldier on it bites the wall instead of fighting.
- **R6-11** In a raid a clamped ant is fetched only after the attack, so the clamp squeezes all through it.
- **R6-15** Beside a raid column you are squeaked at by two rules at once.
- **R6-16** A Matabele with no colony lives for ever; one whose colony is gone joins any colony near it.
- **R6-19** The prey pile can show fewer termites than the colony counts (after you break a heap, say).
- **R7-5** A big tree falling in sight may stutter the game (up to 2,500 pieces made in one tick; to measure).
- **R7-33** A palm's crown might blink out at the edge of the screen (never seen).
- **R9-18** When a hippo pool dries up, each hippo picks its own new spot instead of the pod going together. *(half fixed)*
- **R9-23** A bull shark that spawned in a hole too small to swim in lies still. *(half fixed)*
- **R12-100** Turning the camera onto a lioness, or coming into range, while she turns: for up to about 5 s her legs walk a turn while her body goes straight, or turns at another time, and her feet slide.
- **R12-101** When her goal changes mid-turn she may finish up to about 2.7 s of the old turn, then turn back.
- **R12-102** On a gentle curve the tail's tip wavers about 5 degrees on a beat of 3 to 6 ticks.
- **R12-103** Near the walk and trot's border a turn starts from a trot pose with a 2-tick blend, a quick leg snap.
- **R13-29** With a simulation distance under about 10 chunks, far eagles are drawn but frozen mid-air,
- **R14-9** Kill a herd's ram and the bachelor who should take it over walks to and fro near his own herd; the ewes have no ram, so no fawns, until a bachelor herd's afternoon visit happens to come within 64 blocks.
- **R14-10** Shoot one of two sparring rams dead with a single strong arrow from far off and the other stands there, not grazing, drinking or lying down, until something frightens or hurts it or the world is loaded again.
- **R14-11** A grown bull born in the herd dies in half the hits of one the world spawned.
- **R14-12** Now and then a fawn laid with new land takes the wrong ewe, and her coat, as its mother.
- **R14-13** After a sow dies, her family may never have piglets again though grown daughters live in it; the boars just never come.
- **R14-14** Kill the sow as she charges out of the hole at night: her body slides backward down the tunnel while the death clip plays.
- **R14-15** Kill a python in one blow (or have its chunk unload) in the at most 8 seconds it is luring a piglet: the piglet walks back to that spot and stands there day and night until the world is loaded again; only fright moves it, for a while.
- **R14-16** Teleport (`/tp`) or pull on a lead a python that is coiled: the snake stays drawn at the old spot while its head box is at the new one, and as it uncoils it snaps back to the old spot (at the new height, so possibly inside the ground or in the air). Dug from under, it falls but is still drawn floating.
- **R14-17** Leave the world in the 3 to 4 seconds after the young warthog disappears down its throat: on return the python is hungry and hunts another. The other way round: with the pair in loaded land that stands still (past the simulation distance) for the rest of the duet, the python counts as fed though the young one is still alive beside it.
- **R14-18** You kill the snake (or the badger) as it lunges, and up to a second later the dying body still hurts you and knocks you back.
- **R15-7** Shears on the ball of bees hanging from a branch give 3 honeycomb (or an empty bottle, two honey bottles), with no anger, because a cluster is gentle.
- **R15-8** Mostly a creative player (never hurt) who stays within 50 blocks: after 4 to 5 minutes the cloud is empty, yet the hive stays "angry", its wall thin and no bees out, until the player goes past 50 blocks or under water.
- **R15-9** Change a resource pack or the language, or press F3+T, in a world where a real bee was drawn before: the still bees on hives keep the wing and leg pose that bee last had, until the next reload.
- **R15-10** Walk away from a swarm that flies the other way and there may be one short hitch.
- **R15-11** A little frame time lost for each swarm in view.
- **R16-9** Leave (or quit) in the 50 seconds a spider eats below ground; back again, the prey's body lies in the chamber some 10 seconds and is gone, and no ball of hard bits is pushed out that night.
- **R16-10** A spider whose next plant is up a two-block ledge stands at its foot for the whole search (up to 3 game hours) and visits no other plant. One whose burrow is fenced off while it is out stands at the fence for good. An insect up on such a ledge holds it 90 s, then again after 30 s.
- **R16-11** Put a block on the hole while the spider digs, and at its next load of soil the block is gone, with no drop. (A chest spills what is in it, but is lost itself.)
- **R16-12** Drain or fill the water where one hangs: it stays there in the air or inside the block until it is killed or the player goes 64 blocks away.
- **R16-13** After `/time set night` in an older world, water bugs that have flown before may not go to lights again for many nights. Setting the same night again and again gives a moth one hive visit and one turn round each lamp in all.
- **R16-14** A cicada from a spawn egg, or one you named, is on the ground at the foot of its tree each time you load the world, and flies to another tree two seconds later. The ones that come by themselves are never saved, so they are not touched.
- **R16-15** Break the grass, reed or lily under a resting dragonfly at dusk, at night or in rain, and it sits on nothing in mid-air until the morning or the end of the rain. By day it darts off from you first.
- **R16-16** Touched, it should hop away one to three times. With you still within 4 blocks it often hops once and lies flat beside you.
- **R16-17** Rare: a cricket lies flat and silent in the open and never moves again until something comes near it.
- **R17-4** The command says "No big cave of the highland within 3000 blocks", or names a farther one, though a steppe with caves lies 2,050 to 3,000 blocks off. The first time it is used far from any steppe already seen, everything stands still for about 1 to 2 seconds for every steppe near.
- **R17-5** Now and then a hero kopje's rock fills a cavern's sinkhole or part of its rooms, or a baobab stands on its thin roof or in its hole. By my estimate about 1 cavern in 35 for kopjes, and 1 or 2 in 100 for baobabs.
- **R17-6** A player breaks the lowest bit of a short hanging root and the whole strand drops; put back under the same roof, a root will not stay.
- **R17-7** An explosion in the dead forest can make one hitch, bigger the more dead wood it takes. One axe chop costs little.
- **R17-8** With a base on the flats, doors or traps on wooden plates or tripwire go off by themselves as the weeds roll by all day. A lit portal in their way takes them into the Nether, each one loading (or making) the land at the other end, where it lies until it falls to pieces (at most 3 minutes).
- **R18-9** The player breaks an acacia's outer leaves and the hanging thorns, pods or leaf wisps under them stay in the air.
- **R18-10** A rare short stop as a young fig grows at the edge of the loaded land.
- **R18-11** The tree is gone, its roots still run down the rock with nothing over them.
- **R18-12** Cutting tall rose plume grass with shears gives the grass only when the lower block is hit. Hit at the plumes, the half in front of a standing player's eyes, the whole plant is gone and nothing drops.
- **R18-13** Dig up a green resurrection bush (or a blooming fireball lily), set it back in the same block and pour water on it: it stays at its middle look, not green in a quarter of a minute, till the old plant's time is up.
- **R18-14** Plant a river lily corm, an impala lily seed or any woodland seed or rhizome in the wrong spot and break it again: the item is gone. Every crop and sapling of Minecraft gives it back, and so do the mod's own horned melon, lotus, tsamma melon and flats plants.
- **R18-15** Pick-block on a woodland bush, black thorn, impala lily and the like does nothing from almost every side, though pointing at the plant outlines the whole of it.
- **R19-4** Play a little with Ambient at 0, turn it up beside a waterfall or in a grove: no sound until one has gone out of its hearing and come back.
- **R19-5** Nothing seen; after leaving a world its client-side chunks stay in memory until another world is entered (matters only with little memory).
- **R19-6** With the Blindness or Darkness effect (or a very short view distance) everything goes black, but light shafts up to 44 blocks off and the falls' rainbow (up to 80) still glow in the black.
- **R19-7** After a resource pack change (or F3+T) that moves the block pictures about, some earth edges may show bits of other blocks, till the next reload. Needs chunks being built during the reload, so mostly while land is still loading or on a server (single player is paused meanwhile).
- **R19-8** When a trunk turns dead or burnt, one hole in sixteen (its halves in two chunk sections) can keep the old bark on its lower half until something near it changes.
- **R20-33** The lionesses kill across a pan's arm, a ravine or your fence from the den. The male and the cubs set off, stop at the nearest point on their side and stand there, facing the kill, through the night and the next day: no patrol, no drink, no resting, until the meat is gone.
- **R20-34** Put a fence or a wall between a calf and its mother, or let her stand behind a 2-high ledge or a wide trunk: the calf walks on the spot with its face against it for as long as she stays there, even with an open way round. If she is penned and it is not, that is until it grows up.
- **R20-35** The bull is killed, by you or by lions. The cows live on but no calf is ever born, and the herd only gets smaller. New buffalo come only with new land.
- **R20-36** It falls into a dug pool, or a river bend with a raised bank. It swims to the nearest bank, pushes against it and bobs there, though there is a low bank a few blocks along.
- **R20-37** On a slope or beside a trunk (they rest under trees at midday, when births come) the fawn appears inside the block at its mother's left. It is hurt at once, and the whole herd bolts with nothing there. The fawn's hidden first day is over before it began. A gemsbok calf beside a one-block step is not hurt, but lies sunk in the ground for its first 2.5 minutes; beside a trunk or a two-block step it can suffocate.
- **R20-38** A grown son driven out by his father never joins anybody: he turns round every 10 seconds.
- **R20-39** For the fawn's first day (about 7 minutes of daylight) the herd walks toward home, back to the fawn, toward home again, and hardly grazes.
- **R20-40** A ewe in a pit or behind a fence, over 12 blocks from the lead ewe: the ram trots at the obstacle most of the morning and afternoon, every day, instead of grazing.
- **R20-41** A fawn whose nearest tall grass is behind a fence stands and walks at it all day instead of lying hidden.
- **R20-42** Kill a grazing impala outright: in a quarter of a second it is on its belly, then rolls over, instead of falling from its feet. If you are within 8 blocks it may then switch to the standing death half way.
- **R20-43** On the morning after a litter has grown up in the night, the young ones pop up on the grass over the burrow, walk a step or two there, drop back into the tunnel, and come out of the hole in one clump with their mother. The same happens that night if something comes to the mouth.
- **R20-44** In the days when a first litter is half grown and a second one is born, two young warthogs come up the tunnel exactly inside each other and part only on the grass.
- **R20-45** Nothing to see but a family that stays small: a sow the boar did visit never has piglets.
- **R20-46** A boar who comes home late from a sow backs down into the burrow where his mate already lies, and in the morning the two come out as one.
- **R20-47** A leopard tortoise that has walked or been pushed into water over its depth floats there almost on the spot, a block in about half a minute, and may spend its night there.
- **R20-48** Tie a warthog to a fence post 7 to 10 blocks from its chamber, or stand at the mouth holding its lead at dusk: once it lies down inside it is pulled up through the ground and hangs there lying, asleep, till morning.
- **R20-49** Lay planks or a floor over the trench, or put a fence across its top, with the family inside. In the morning they come out through it.
- **R20-50** A piglet you gave a name tag, or lead about, is drawn off and swallowed whole: no drops, no death message.
- **R20-51** Build a pen close round a coiled python. When it uncoils, its head is put 2.5 to 5.5 blocks away (by its size), past the fence, or inside the wall, where it takes damage until it is out. Leaving the world while it lies coiled does the same.
- **R20-52** Stand right against the inside of your one-block wall with a python facing you just outside: it hisses at you through the wall and bites you through it. The badger snarls and snaps the same way; through a door, a pane or a fence more easily still.
- **R20-53** Dig under, or put a block into, the back half of a python lying uncoiled: the body does not sink or give way until the snake crawls off.
- **R20-54** Kill it in its hiss or its coiled fortress: one or two more hisses come from the dead body.
- **R20-55** Hold the shears on a ripe hive for six or seven cuts, no fire under it. Its angry cloud pours out at you. Within two seconds (between 9:00 and 15:00, dry), while they chase you, the whole colony pours off the same comb a second time as a calm swarm, more bees than there were, and flies off; the comb turns old and empty. When you get away, the angry cloud flies back, settles on the empty comb and vanishes into it.
- **R20-56** Breaking into a hollow hive, and breaking it away once open, takes 3 seconds each with any tool, a diamond axe too, while the trunk round it and an empty tree hole go quickly.
- **R20-57** Right-click one of the real bees (or the queen in an opened hollow) with a lead or a named name tag. It takes it. A little later the bee goes into its hive, or you walk away, and the item is gone for good.
- **R20-58** Stand within 16 blocks of a hive (or near a flying swarm), change the language or a resource pack, or press F3+T. Nearly always fine; now and then the game stops with a crash report.
- **R20-59** The fix of R16-3 sends it out again after `/time set night`. Each time it skips the patches of the times before, going further off, and when all within 12 blocks are used up (sooner where plants are few) it climbs out and goes straight home.
- **R20-60** Two crickets on the far side of a fence, or up a two-block ledge, within 6 blocks: the spider stands there turning from one to the other, and neither searches on nor goes home, dawn or not.
- **R20-61** Dig down beside the hole and in from the side. The spider lies there and does not react to being hit.
- **R20-62** Hit it just before it picks its prey up: the prey is gone, and two seconds later its body is back on the ground.
- **R20-63** At the edge of a savanna with a rocky steppe river near, the strip outside gets somewhat more monsters at night than the rule means (each 4 chunks of river in reach allow about one more).
- **R20-64** A moth circles your torch or lantern. Break it or carry it off: the moth goes on flying round the empty spot for up to 2 minutes, then rests 2 to 4 minutes beside where it was.
- **R20-65** A moth is crawling in among a comb's bees or over a hollow's sill, and you punch it once, or your sword's sweep touches it as you fight the bees. If it lives, it stays there with its legs walking, day and night. It does not squeak, fly off or react to you.
- **R20-66** At night you break a wild comb with a moth on it: the moth goes on sitting where the comb was. From a felled or broken hollow the moth is unseen; up to a minute later it appears in the air and walks a few steps on nothing. In 1 of 6 raids it drops dead there, "stung" by bees that are gone.
- **R20-67** You walk about or build round a lone tree (common in the open savanna). A cicada low on the trunk gives its frightened squawk, stays where it is, and squawks again about every 15 to 19 ticks (just under a second), until you step away or stand quite still for 10 seconds.
- **R20-68** You hit a cicada on a trunk. Its body slides into the tree and is gone from sight, or (a trunk one block thick) comes out behind it; killed by something that does not push it, it lies on its back in the air at the bark, its half in the wood. It never drops at the foot of the tree in front of you, as the code means it to.
- **R20-69** In the savanna by day, cicadas come to sit and sing on the log walls or pillars of a player's house, inside too where a log stands to the top of its column with a free side. The plan says "real bark of living trees only".
- **R20-70** In the evening or at night at a river bank with half-eaten fish on the shallow bed, an armored cricket leaves the grass, walks into the water and creeps along the top at about a block in 36 seconds. Over a fish one block down it "eats", floating above it; over one two blocks down it gives up there and creeps back out.
- **R20-71** The player chops an acacia through and quits (or dies and wakes far away) while it creaks or falls. Back in the world: if it was already swinging, the whole tree is gone and no log lies there; if it was still creaking, the bare dead tree hangs over its cut foot for good and no longer rots, falls or answers to the axe.
- **R20-72** A creeper goes off in or beside a shepherd's tree, corkwood, rock fig, river tree, fever tree or mopane and takes the middle of a bough: the outer half with its leaves stays in the air. Cut by hand it would come down within a second.
- **R20-73** A fallen log that lies against another giant tree crumbles after its time (days for a rotten one, some months for a sound one) and eats the lowest blocks of the living tree beside it, which may then fall. The same for a player's build of this mod's logs standing where the log's shape reaches.
- **R20-74** The player plants a mopane seedling within about two blocks of another mopane, or under a ceiling 2 or 3 blocks up. Days later, as one gets its taller trunk, it falls over with a crash and lies there as a log.
- **R20-75** After `/time set day` in an old world no young trees come up in land the player had already been to, however much it rains.
- **R20-76** With `doDaylightCycle` off, or `/time set day` each evening, a picked or fallen bunch stays bare for good. After one `/time set` some trees may wait up to one round (10 days for figs, 30 for doum nuts).
- **R20-77** The python waits by the warthogs' burrow in the late afternoon; the owner types `/time set day`. It lies there until 18:30 of the new day instead of living its day.
- **R20-78** A hollow trunk killed by fire, which should smoke for a short while, smokes on until the old day number comes again. A tree that has once been through a fire is not touched by the next. Both end when the world is closed and opened, as neither is saved. A fallen log also waits that long with crumbling away, and that does not end with a restart.
- **R20-79** Quit in the half second to second between the bug's grab and its first sip, and come back: the tadpole or small fish hangs on it without moving, cannot be hurt, and is neither eaten nor freed until the bug hunts again, is hurt or dies. Rare.
- **R20-80** Wade through mud, quit with muddy arms and legs, open the world again: your own arms, your body in third person and your muddy footprints are clean, though the game (and other players) still has you muddy. When the mud next dries or washes a step it is suddenly all there again.
- **R20-81** Build a wall or fence between a crocodile and her nest while she is off it, or lead her out: she presses at the nearest point day and night. She does not sun herself or go to the water, and (as any guarding mother) does not hunt. If the nest is dug up meanwhile she goes on guarding the empty spot. The hatchlings kept from their nursery place and the bullfrog father kept from his eggs stand the same way, only until their days of care are over.
- **R20-82** Two crocodiles, monitors, bullfrogs, crabs, snails, catfish or tilapia with the nearest ready mate behind a fence or in the next pool: the suitor stands at the fence two minutes at a time, a two-second pause between. A second mate beside it, a block farther than the first, is never asked, so the pair you expect does not breed. A male crocodile does not hunt meanwhile.
- **R20-83** A tilapia in a pond with a second pool of thick algae beside it swims at the bank between, waits 5 to 15 s and swims at it again: it never feeds on the thinner algae in its own pond. A crab, a snail, a monitor, a bullfrog, a hyena or a flock of vultures does the same with food behind a fence or glass. None starves (hunger kills none of them); the player sees an animal busy at a wall.
- **R20-84** A stick or dry tuft on the ground in a walled yard or a narrow gully near a nest being built: an eagle circles low over it for hours, does not hunt, and the nest is not finished while that stick lies there.
- **R20-85** (a) You drain or fill a hippo pool while the pod is out grazing at night. In the morning every hippo stands on the grass, even with a lake 15 blocks away, and never goes to water again; it only grazes by night. (b) You bring a hippo to your own lake far away (a lead, a boat, `/tp`). It never swims about there and never goes out to graze: it floats at one spot. If it is put down on land beside the lake it does not go in.
- **R20-86** A male bullfrog that has laid with a female guards the eggs. Lead him, boat him or send him away (another base, the Nether) before they hatch: from then on the game loads the eggs' land on the spot once a second as long as he lives in loaded land, a small hitch each time; if that land was never made (the same numbers in the Nether), it is made.
- **R20-87** Hit a grown warthog; it charges and hooks. Kill it in that moment and the dying body still takes two hearts and tosses you. The tortoise's snap has the same gap (half a heart), but only if your second blow kills it.

## Waiting for your call (26)

Code review findings whose fix changes how the game looks or plays, or a balance number, so nothing is
built until you say. Each has what happens today and my pick. Answer whenever you like: tell Claude the
number and what you want.

- **R3-20** (the insect body) The work goals run at half the speed their numbers say, and the numbers copied from them do not
  - *Your call:* The pace of work near you and away. Today a real digger bites once a second and a real forager cuts 5 seconds at a plant (their goals count every other game tick), but the colony's numbers (builders and foragers while you are away or out of sight) bite and cut twice as fast. Make the numbers work at the pace you see (away digging and cutting at half today's speed, so mounds and stores grow a little slower while you are away), or speed the real workers up to the numbers (twice as fast as what you have watched)? My pick: the numbers slow down to what you see, then I run the away tests and tell you what moved.
- **R3-21** (the insect body) The insects never ask the `mobGriefing` game rule
  - *Your call:* The mobGriefing game rule. Today termites and Matabele ants dig, plug and eat blocks whatever that rule says (the animals obey it). Keep the colonies digging and sealing their own nests with the rule off (without it the mod does not work), and let the rule only stop termites eating hay bales a player put down? My pick: yes, and I write it in the design notes.
- **R3-33** (the insect body) Goals count their own ticks at half pace, so most written times are double (the list BUGS 35 and 357 did not name)
  - *Your call:* Times written in the insects' goals. Most goals count their own ticks, which come 10 a second, so every written time is really double (a give-up of "a minute" is two, a chase of "10 seconds" is 20). Nothing looks wrong in play: these were tuned by eye. Leave the pace as it is and write the real times on the numbers (no change in play), or halve the waits so they mean what they say (insects give up twice as fast)? My pick: leave the pace, fix the notes; it goes with R3-20.
- **R3-40** (the insect body) Only one bite in half a second lands on one body
  - *Your call:* Many soldiers on one ant. Today only one bite in half a second counts on one body (Minecraft's rule for any mob just hurt), so ten termite soldiers on one ant bite like two, while ten ants on one termite all count. Should every soldier's bite count (a mobbed ant dies about as fast as the numbers say; raids near you cost more ants)? My pick: yes, it is what real soldiers do, but it makes watched raids costlier, so it is your call.
- **R3-41** (the insect body) A living clamp nearly always costs the leg before care can save it
  - *Your call:* A termite soldier clamped on a leg. Today each squeeze (every 20 seconds) may cut the leg, so an ant that walks home clamped keeps its leg only about 1 time in 3 (minor soldier) or 1 in 8 (major), against the 9 in 10 the papers give when nestmates take the head off in the nest. Take the leg roll out of the squeeze (it only hurts), so the nest's care is the one place that decides the leg? My pick: yes.
- **R3-45** (the insect body) In Peaceful the nest defence runs but can do nothing; the sting is not "2 hearts" off Normal
  - *Your call:* The ants in Peaceful. Today the nest's defenders still pour out, chase and squeak at you in Peaceful, but their sting does nothing (Minecraft switches mob damage off). Leave it (bees do the same) and note it, or have them only come out and look in Peaceful? My pick: leave it, note it in the design notes.
- **R4-9** (how bodies are drawn) A mud coat on one of Minecraft's own animals is kept and sent but never drawn
  - *Your call:* should Minecraft's own animals (pigs, cows, horses) show mud after walking through it? Today they carry the mud as numbers and shed bits of it, but look clean. My pick: leave them clean (a mask per vanilla animal is art work for little gain) and stop giving them a coat at all.
- **R4-29** (how bodies are drawn) A crocodile's or monitor's drawn head over a bank is up to about a block from its head hit box
  - *Your call:* should a crocodile's and monitor's hit boxes follow the body where it lies over a bank (head dipped to the water, chest up on a step)? Today the hit boxes stay level at the animal's own height, so a swing or arrow at a dipped head can pass through it. My pick: yes, but only after it is seen in play to matter; it is server work for every crocodile and monitor every tick.
- **R4-32** (how bodies are drawn) A dying buffalo or lion on a step drops its tilt at once and dies with its legs hanging in the air
  - *Your call:* should a buffalo or lion killed on a step fall along the slope it stood on? Today it straightens level in a fifth of a second and its death plays with one end hanging over the lower ground. My pick: yes, keep its tilt through the death.
- **R5-9** (the termites) Three "the termites are stuck" judges all fire long before a fresh layer of soil has set
  - *Your call:* should a mound's stage wait for its soil to set before the next stage starts? Today the stage moves on after 1 and 5 idle minutes whether or not anything is stuck, so drying soil sets the pace and termites build from outside most nights. My pick: yes, the stage waits (your own rule that soil must set first), and building from outside comes only when a spot is truly cut off; a watched mound's stages may then move on more slowly.
- **R5-11** (the termites) The mound's growth rate was set for 60 workers; with today's 200 a full mound takes about a third of the 20 hours asked for
  - *Your call:* how long should a full colony take to raise a full mound? Today a colony of 200 workers earns 52 blocks a day, so the full mound stands after about 6.5 hours of play. My pick: 0.075 blocks a day for each worker (17 a day at 200 workers, the 20 hours you asked for; a young colony of 20 builds 3.5 a day), which keeps "weak early, growing over many hours".
- **R5-17** (the termites) The foragers lay the comb themselves; real comb is built by the young workers from their droppings
  - *Your call:* who should build the fungus comb? Today the old foragers walk down into the garden rooms and lay the comb themselves, and the young nurses never build it. My pick: the young workers lay it, as the design says and as real Macrotermes do; it is a real detail the player can watch.
- **R5-22** (the termites) The dead mounds near the player all turn into humps within about a month of play, while new land keeps showing standing ones
  - *Your call:* how fast should a dead mound slump? Today spires go in about 5 days and the whole mound is a 4-block grassy hump after about a month of play, so the land you live in ends up with only humps. My pick: spires and comb as today, but the body's slump about ten times slower, so a standing dead cathedral stays a landmark and a Matabele home for a long game, as real ones do for years.
- **R5-62** (the termites) Beside a spectator the counted foragers cut the grass in plain view, so most of a watched night's foraging is done by termites that are not there
  - *Your call:* in spectator, should grass be cut by termites that are not there? Today the counted foragers eat the grass in front of a spectator's camera, because on 2026-11-13 you said things may appear in front of a spectator (for the raids). My pick: in front of any player, spectator too, only real termites cut grass; the numbers keep to what nobody looks at. Insects appearing for a raid in front of a spectator stay as you chose.
- **R5-66** (the termites) Termite soldiers never bite a player, though the comments and the plan say they lunge
  - *Your call:* should termite soldiers bite a player who breaks into the mound? Today they never do: they come, drum and stand. Real Macrotermes majors bite whatever comes into a breach and draw blood from a hand. My pick: yes, a soldier bites a player who stands within reach of a breach he made or who hit a termite, for small damage (1), through the nest defence part the Matabele already use (it leaves creative players and spectators alone).
- **R5-67** (the termites) The drumming is felt 16 blocks round the trouble through solid ground and is never passed on, and the nest's "does it reach" is a second rule, so the colony calls out soldiers that never hear
  - *Your call:* should the alarm be passed on from soldier to soldier, as real termites drum it along their galleries? Today a raid far out is answered only by the soldiers within 16 blocks of it. My pick: yes, the relay (it is the real behaviour), built with a balance check on a soak, because more soldiers would then reach far raids and too many soldiers at once wiped raids out before.
- **R5-87** (the termites) Leaf litter is in the diet on paper only; in the mod's savannas there are almost no leaves it matches
  - *Your call:* should termites eat the giant trees' dead leaves? Today they eat no leaves in your savannas (only vanilla leaves cut off a tree count). Real Macrotermes eat a lot of leaf litter. My pick: yes, the dead leaves lying under the crowns, 2 pieces each, not "rich" food (no gallery is dug out to them).
- **R6-12** (the Matabele ants (not raids)) One continuous size spread, but two bodies decide everything, and 77 in 100 workers get the full major's numbers
  - *Your call:* Each ant has its own real length (5 to 18 mm), but only how big it is drawn and how much it carries follow it. Health, bite, breaking the termites' mud open, scouting and leading a raid all go by which of the two models is nearer, split at 10.6 mm: a 10.5 mm ant has half the health of a 10.7 mm one, and 77 in 100 workers count as full majors. Should an ant's strength follow its own length? My pick: yes: health and damage by length (as the carry load already is), breaking in and scouting from about 12.5 mm up (about 60 in 100).
- **R6-13** (the Matabele ants (not raids)) The sting can kill an unarmoured player standing at the nest in about 2.5 seconds
  - *Your call:* How dangerous should a Matabele swarm be? Today each sting is 2 hearts and up to 20 defenders sting, so a player standing still at a provoked nest with no armour dies in about 2.5 seconds (iron about 5, diamond about 10), while a player who keeps walking is almost never stung (R3-37). The real sting is among the most painful of any ant and not dangerous. My pick: painful, rarely deadly: keep 2 hearts a sting but let the whole colony land at most one sting a second on a player, with the pain (slowness, the red edge) growing with each sting; build it together with R3-37's fix.
- **R6-17** (the Matabele ants (not raids)) The colony's hunger counts only the adults, while a new worker costs 11 termites
  - *Your call:* A new worker costs 11 termites (6 for the queen's egg, 5 for the larva), while a grown worker eats 3 in its whole life; yet "hungry", which sends out the scouts and raids, counts only a day of the adults' food. So the queen and the young empty the pile and the colony flickers between fed and hungry. My pick: keep the 11 (no paper figure for what a Megaponera larva eats is known to me), measure a 10-day soak first, then let "hungry" count the whole need: the adults, the queen's next egg and the hungry larvae. No new number.
- **R6-18** (the Matabele ants (not raids)) Egg and brood times are minutes on a scale where a game day is a real day
  - *Your call:* An egg comes 3 minutes after the queen's full meal, hatches in 1 minute, and the larva grows as fast as it is fed, so a fed colony turns termites into workers within minutes, while a worker lives 60 game days and a wound takes a day. Real ponerine brood takes weeks. My pick: look up the real Megaponera times and put them on the same day-for-a-day scale as the rest (then the young limit of 10 and the queen's rate need a second look with R6-17), or, if fast brood is wanted for play, write that down in the species file.
- **R6-33** (the Matabele ants (not raids)) A dead Matabele worker leaves no body
  - *Your call:* A Matabele killed in the field vanishes in a puff today. Should it lie there as a body, as the termites' dead do? My pick: yes (real dead raiders are left where they fall); it is one line, and the body crumbles by the rules already there.
- **R8-3** (the world) Biome mods that are data packs lose all their biomes
  - *Your call:* With a biome mod that is a data pack (Terralith is the best known), should its biomes show? Today none of them would: our big-savannas change empties Minecraft's own zones, the only ones that use the world's own biome list. My pick: yes: when the game finds biomes in the world's list that no TerraBlender region gives, Minecraft's zones come back for that world (its biomes show there, along with Minecraft's own small savannas, and those zones' edges cut some big savannas again), and the log says so; with no such mod nothing changes. The other way: leave it, and note that data-pack biome mods do not work with this mod.
- **R9-19** (the river hunters) Several small things, listed in the review file
  - *Your call:* Hippo paths. Today the ground a pod walks wears to path blocks and never heals, a player's lawn by a pool too (only with mobGriefing on). Let worn paths grow back to grass when no hippo has walked them for some days? My pick: yes, slowly. (The other small things in this finding need no call.)
- **R9-44** (the river hunters) Small things in the monitor
  - *Your call:* The monitor in water and on mud. Two looks: hunting in the water it leaves by Minecraft's plain hop, not its own climbing-out move, and on soft mud it steps and hops the plain way because its moves never start there. Worth the work to give both its own moves? My pick: not now (small, and only a look); say if you have seen it and it bothers you.
- **R11-22** (the new raid code) Numbers
  - *Your call:* Real ants in one raid. `most_real` is 75, while the project's aim is about 50 to 60 real mobs for a whole colony. Lower it to about 50 (the rest of a big raid goes along as numbers, as now), or keep 75 for the look of a long column? My pick: keep 75 unless you see lag in a big raid; it is your eye that decides.

## Behind the scenes (222)

Code review findings no player sees: code that will cost us when building on it (speed not yet measured,
rules in two places, gaps in the checks) and tidy-ups. *Open* means looked at and left for the reason
given; *half fixed* says what is left; no word means nobody has started it.

### Will cost us when building on it (52)

**Round 1, the colony brain** (`docs/reviews/full/round-01-colony-brain.md`)

- **R1-31** Every colony ever made ticks once a second for ever and marks the file changed
  - *Open:* to measure, in a big explored world (not done; no such world at hand). Checked now: marking the file only on a change saves nothing, since a colony's clocks (ages, meals, the garden) change every second it lives as numbers; the ...

**Round 2, the legs** (`docs/reviews/full/round-02-legs.md`)

- **R2-16** A search that finds no way costs about 20 ms, most termite walks run it twice, and nothing limits how many run in a tick
  - *Half fixed:* grade B now: measured in the termite stress scene (`stressTermiteColony`). A search that finds no way is rare there (0 to 2 in a minute's window), but one alone costs 36 to 57 ms and makes its tick 50 to 64 ms: one slow tick now ...
- **R2-18** Big step costs fight the fixed cap, and the mud test hides it
  - *Half fixed:* measured and the mud fixed. `SoftGroundSearchTest` (framework): a band of soft ground 8 wide that must be crossed is "no way" at 12 a step with the game's 6,000 and is crossed at 4; wet mud now costs 4 ...
- **R2-29** The way through a chimney mouth still uses one body's lengths
  - *Open:* left on purpose. Checked now: only the termite worker fits the tunnels (the tag `fits_termite_tunnels`), so only it takes a mouth's tube; the king, queen and nymph pass only the old chimney crown block, which no mound builds any ...
- **R2-39** A mind pays for the same "no way" again a tick later, and a builder can ask 24 times in one tick
  - *Half fixed:* `Errand.walkOn` now treats a walk the legs gave up as "no way" (R2-2's fix): no second ask a tick later. Open: `BuildMoundGoal`'s many asks in one tick (round 5).

**Round 3, the insect body** (`docs/reviews/full/round-03-insect-body.md`)

- **R3-34** What "may I start" costs per idle worker
  - *Open:* to measure. Nobody has counted the calls and the time of each goal's `canUse` in a full day-time nest; R3-23's wait takes the dearest of them (the nurse's three searches) down to once a second.
- **R3-42** The cost of a raid near and as numbers is not the same kind of thing
  - *Open:* to measure. A soak line per real raid (raiders, bitten, clamped, legs lost, dead) beside the away dice; no code change before that, as the finding says.

**Round 4, how bodies are drawn** (`docs/reviews/full/round-04-bodies-drawn.md`)

- **R4-2** Every muddy animal near the camera is drawn two or three times over
- **R4-3** Every young worker is drawn twice at any distance
- **R4-4** The clamped-head layer finds the leg by the drawn model's plan, not the full model's, and builds the plan's name for every bone
- **R4-11** What the player sees of these parts has no automatic check outside the films
- **R4-14** The bullfrog's head tip relies on every clip it plays keying the head, and nothing checks it
- **R4-19** Each walking insect re-reads its walk clip's speed note as text every frame
- **R4-20** Every insect the client knows searches for edges and corners every tick, drawn or not
- **R4-21** The crocodile and the monitor read the ground under every joint every frame
- **R4-31** A doum grove makes each chunk rebuild redo every crown, and a ripening bunch redoes a whole crown

**Round 5, the termites** (`docs/reviews/full/round-05-termites.md`)

- **R5-13** The proof and the game judge "what job is here" in two places that already differ
- **R5-26** "may the colony change this block?" is answered in about a dozen places, each a little differently
- **R5-28** What the player sees and no test checks
- **R5-70** "a foe is near", "is this termite safe", "does the trouble reach" and "the trouble is over" are each judged in three to five places with different distances and clocks
- **R5-82** What the player sees of this half and no test checks

**Round 6, the Matabele ants (not raids)** (`docs/reviews/full/round-06-matabele.md`)

- **R6-22** What the player sees of the Matabele's food, care and defence has few tests, and two tests pass if the hurt ant dies
  - *Half fixed:* tests now guard the rescue out of a column (`aHurtMajorAtTheDoorIsCarriedInByABigNestmateNeverASmallOne`, `aNestmateWalkingHomeStopsForACallingLimperAndCarriesItHome`, each failing if the hurt ant dies), a carrier's meal through ...

**Round 7, the giant trees** (`docs/reviews/full/round-07-trees.md`)

- **R7-3** A tree's growth step is one tick's work, and all trees come due at the same dawn
  - *Open:* to measure. Nobody has timed one growth step of a young and of a grown tree in sight, and the fix proposed (each tree its own "dawn", a big step split over ticks) is only worth its rules if the number is bad. The walk's 4 ms ...
- **R7-6** The whole tree book is written at every autosave, and it only grows
  - *Half fixed:* the book counts as changed only when a tree's record really changed (`Forest.update` compares the record before and after; the line that marked it on every look is gone), so a tree waiting to be out of sight no longer has the ...
- **R7-24** The tree kind files are not the "numbers I can tweak" they look like
  - *Half fixed:* the umbrella thorn's file now holds the numbers its shape really uses and the shape reads them (`UmbrellaShape`: height 25, spread 2.5, fork 0.56, limbs 3 to 4, thickness 5, dome 2; the same trees as before, block for block by ...
- **R7-26** Test gaps on what the player sees
  - *Half fixed:* tests now guard a tree of new land the book missed (R7-15), a rot-killed log crumbling on a slope (R7-16), the ground under a dead young tree (R7-17), a log resting on a mound (R7-11), a scorched leaf (R7-10) and a fallen log's ...

**Round 8, the world** (`docs/reviews/full/round-08-world.md`)

- **R8-7** An oxbow site with no room does all its shape sums 8 times
  - *Open:* to measure. The work is on the world-making threads, not the tick; nobody has summed the oxbow feature's time on a flight along a river. To do first: `tools/flight.sh` with the feature's time summed; the fix (find the river's ...
- **R8-12** Twelve spawning groups are tried on every tick in every chunk, everywhere
  - *Open:* measured, grade B now, open (2026-11-24, `SpawnerCostTests.whatTheSpawnerCostsForOurGroups`, run by name, in the `stress` category). One try of a group with no spawn list costs 27 ns in solid ground (most tries: the spot's height ...
- **R8-19** In a Large Biomes world the cave filling looks at the wrong map
  - *Open:* proof owed, and only Large Biomes worlds. That such a world reads the same two cave files is from memory of Minecraft's noise settings (mine agrees with the review's), and nobody has looked at one. The fix is a density function ...

**Round 9, the river hunters** (`docs/reviews/full/round-09-river-hunters.md`)

- **R9-2** Every search for entities in the world walks every body hit box of every animal
  - *Open:* to measure. The cost of the body hit boxes is a sum from counts (0.3 to 0.6 ms a tick for a full river), never measured, and fewer beads changes where each animal can be hit, which is how it plays. To do first: the full-river ...
- **R9-8** Every crocodile route may search four times as far as a zombie's, and failing routes are asked again and again
  - *Open:* to measure. A follow range of 24 to 32 with far sand reached in legs is a change to how crocodiles find their banks, and the cost of the long searches was never measured. To do first: the scene named (a hungry crocodile, a cow on ...
- **R9-9** Two wide searches of the land done in a single tick
  - *Open:* to measure. Both searches read loaded land only; their cost (5 to 15 ms once, by sum) was never timed, and the fix (rings, a search spread over ticks, eggs lost after some failed tries) adds rules and one change in play (a female ...
- **R9-35** What the otter is doing lives in five places, and every A finding above is a state left behind when one of them ended unplanned
  - *Open:* left on purpose, a design note. The bout and the held catch as their own classes with one "end, whatever happened" door is the first step of the next thing added to the otter (breeding, the pet); done now it would move approved ...
- **R9-42** The code that starts a staged move exists three times
  - *Open:* left on purpose for the Motion Studio. Moving the monitor and the hippo onto `MoveRider` touches approved moves, so it needs the monitor's course and its frame films; it belongs with the next change to their staged moves.

**Round 10, the river's small life** (`docs/reviews/full/round-10-river-small-life.md`)

- **R10-10** The two frog steps before breeding can end with nothing, and a hungry frog searches wide 5 times a second
  - *Half fixed:* the hungry frog's search box is 3 high, not as high as it is wide, and a guard told to see nobody off searches for nobody (`GuardPlaceGoal`). Tried and taken out again: a one-second wait after a look that found nothing; in the ...
- **R10-18** Small searches that run more often than they need
  - *Half fixed:* a snail looks round for what it fears 4 times a second, not every other tick, and a mother crab counts the crabs round her only once her eggs are due. Open: the crab's three avoid goals as one look (small, not measured).

**Round 11, the new raid code** (`docs/reviews/full/round-11-raids.md`)

- **R11-17** Near and away still differ in how often a colony raids
  - *Half fixed:* the last leave is 18:00, not 19:00 (`megaponera_analis.json`, `hours`). Measured from the 2-day soak's raid diary (86 raids): from the muster to the attack's start takes 0.9 game hours at the median and 1.4 for the farthest spots ...

**Round 12, the animation engine** (`docs/reviews/full/round-12-animation-engine.md`)

- **R12-6** The pair check sees only part of a looping prey clip, at one phase, and not the blend or the walk
  - *Half fixed:* a looping prey clip is posed for at least one whole loop, and each spot's first bite is also measured against every moment of the prey's loop (flag: "the bite misses at other moments of the loop"). Left: the blend into the hold ...
- **R12-12** The offline dragged tail is its own simpler rule, never matched against the game's TailDrag
  - *Open:* the label part was done with R12-2 (the dragged tail offline says "rough, not counted"). Matching it against the game's `TailDrag` was not started: it needs the game's rule moved into a table both read.
- **R12-22** Nothing measures that the offline pose is the game's pose; `match` only puts pictures side by side
  - *Half fixed:* for the animals there is now a measure, `python tools/pose_match.py <animal> [clips]` (films each clip on a still animal with the recorder on, poses the same moment offline, sets every box corner beside the game's; over 0.2 px ...
- **R12-25** `two_bone` gives wrong pieces (and says "no miss") when the target is close, and crashes at the root
  - *Half fixed:* a target nearer than the limb can fold to is reported as a miss, and a target at the root itself no longer crashes. The shape for a too-close target is back as it always was: `claude/review-fix-b6`'s right shape changed the ...
- **R12-26** A pole along the leg's line crashes `two_bone` and flips the knee 180 degrees as the target crosses it
  - *Half fixed:* a pole exactly along the leg's line no longer divides by nothing (a second way takes over). The knee still changes side as the target crosses that line: `claude/review-fix-b6`'s easing near the line changed the monitor's approved ...
- **R12-65** `MoveRider`, the planned one home for block moves, lacks two lessons of the monitor's copy, and the drawing half is copied three times
  - *Half fixed:* `MoveRider` has the two lessons: its room checks for up, down and out ask for the middle line too (no change for the otter: its feet stand 0.22 blocks out, so the middle is always one of the feet's columns), and a move cut on its ...
- **R12-75** The footage check compares the video against its own mapping, and a video whose sound outlasts its picture passes
- **R12-76** The footage is never lined up to a footfall, so the two pictures can sit half a stride apart
- **R12-83** The turning bench's air fill is too big, so its walkers stand in the ground
  - *Half fixed:* each air fill split in two (`turning_bench.film` lines 20 to 21 and 47 to 48) and the bench filmed again. Left: `AFTER_JUMP` decided again on the re-filmed bench.
- **R12-84** A start or stop cut off by the end of a recorded stretch is reported as whole
- **R12-85** The turn report's self-test never runs the recording reader
  - *Half fixed:* R12-81's new self-test runs a made-up `body.jsonl.gz` through the reader, the scene's line and `judge` with two pictures in one tick, a jump back, a picture at 1.0 and a heading across 180. Left: play 2.5 (the stride's play), ...
- **R12-95** The turn clips' world-feet check is judged only at the 90 degrees they were made for
- **R12-97** The gentle turns' headline compares a middle with a top; measured alike, the feet slip as much in all
- **R12-98** The turn report's new "curving" line counts turn-clip ticks as the walk, and gentle steered bends as straight going
- **R12-99** The new tests cannot see the faults found here

### Tidy-ups (170)

**Round 1, the colony brain** (`docs/reviews/full/round-01-colony-brain.md`)

- **R1-5** The founding egg's spot is rolled with the queen's own dice
- **R1-6** Comments that still describe the harvester
- **R1-15** Tidy-ups in the food store
- **R1-23** Progress on a leak or a dug block is cleared only when the job finishes
- **R1-25** Two comments sit above the wrong method
- **R1-32** A trip out of range shorter than the grace wipes the last away report
- **R1-33** A colony's dice start the same run after every reload
- **R1-34** Comments from before the harvester left
- **R1-38** Two judges of "it rains"
- **R1-39** The away brain asks the world for eggs and larvae several times a second
- **R1-40** "is the colony here" is worked out again inside parts in the middle of a tick
- **R1-41** The real queen's founding batch has no away guard, unlike her stream laying
- **R1-49** An insect or queen that changes dimension is never taken off its colony
- **R1-50** Small things that reset or never clear

**Round 2, the legs** (`docs/reviews/full/round-02-legs.md`)

- **R2-4** The shared-route code is used by nothing in play
- **R2-5** Log and stopwatch texts are built on every plan, wanted or not
- **R2-6** After a reload a held insect's heading, ceiling side and channel wall are gone
  - *Half fixed:* the heading is saved; the ceiling side and the channel wall are not.
- **R2-10** The shuffle can move an insect 1.5 blocks, its comment says 0.7; its wall check looks at one point
- **R2-12** A sideways crawl ends over a tunnel opening
- **R2-13** Worked out again every tick: the doorway's point list, and up to 64 slope reads
- **R2-15** Tiny correction moves never count as blocked
- **R2-23** The search's guess of the distance left can be too high, so a route is not always the cheapest
- **R2-25** Throwaway objects in the search's inner loop
- **R2-26** Small tidy-ups
- **R2-27** What no unit test covers in the planner
  - *Half fixed:* one gap closed: `aWindowSealedInFrontOfAnInsectIsNoLongerAWayInOrOut` (R2-19). The others are open.
- **R2-34** On the server "is it climbing" reads the value sent to the drawing, a tick late
- **R2-35** Comments in the wrong place or saying the wrong thing
- **R2-36** Gaps in `DoorwayMotionTest`

**Round 3, the insect body** (`docs/reviews/full/round-03-insect-body.md`)

- **R3-1** A stung insect saved while staggering walks at full speed after the reload
- **R3-2** The camera's "film:" name hook is reachable in play
- **R3-3** `WoundOddsTest` is a weak copy of a savanna test
- **R3-4** Comments that still describe the harvester
- **R3-5** A felled insect's load is deleted, while the comment says it drops it
- **R3-6** The lookers' small reach at the entrance lasts one second
- **R3-7** A felled striker still finishes its grip
- **R3-8** A new name string for every insect every tick, for the stopwatch
- **R3-9** Stings add up for life
- **R3-14** The fleeing termite's "startled moment" is only a delay
- **R3-15** Five goals turn the body themselves, five copies of one method
- **R3-16** Leftovers of the harvester ant
- **R3-17** Small loose ends
- **R3-25** `DigGoal`'s "soil waits" check is a harvester leftover, and half of it never runs
- **R3-26** Wrong or stale comments
- **R3-27** `FeedLarvaGoal` and `FeedQueenGoal` carry the same three legs twice
- **R3-28** Mouth to mouth turns the nurse's body from the mind
- **R3-29** `TidySearchTest` checks the rule, not the search
- **R3-36** Small things
- **R3-43** Small things lost over a reload in the middle of a fight
- **R3-44** The headcount's "one died" is written three times in species code

**Round 4, how bodies are drawn** (`docs/reviews/full/round-04-bodies-drawn.md`)

- **R4-5** An insect not yet drawn keeps the worker's body numbers and size 1 for its edge pose, its spine and its turning steps
- **R4-6** Small per-frame allocations
- **R4-7** The texture-exists caches are never cleared on a resource reload
- **R4-8** A lost leg of a species no longer signed up throws an exception every frame it is drawn
- **R4-10** Wrong or stale comments
- **R4-15** Fly clouds do per-fly work each frame that could be done once
- **R4-16** Small fly and tongue mismatches
- **R4-17** A muddy footprint can float over the edge of a block
- **R4-22** Three animal models build their file names from text on every call, and the crab re-registers its bones between looks
- **R4-33** Two writes to shared bones that do not leave GeckoLib's marks as they were
- **R4-34** A dying hippo keeps turning its head and pupils toward what it watches
- **R4-35** Throwaway objects made every frame per animal
- **R4-36** Hand-copied numbers and files read past the resource system
- **R4-37** Wrong or misplaced comments

**Round 5, the termites** (`docs/reviews/full/round-05-termites.md`)

- **R5-29** The mushrooms go by a second judge of rain, come up only for a colony that was near when the rain stopped, and have no socket for the season
- **R5-30** The mound's building pace ignores rain and the season, and leaves no socket for the season source
- **R5-31** The saved soil counts are trusted for good, even after the mound's plan has changed
- **R5-32** After `/reload` with a new `max_height`, a watched mound keeps its old plan
- **R5-33** A mound plan that fails to grow is retried every second with no log line, and the plan stores are never cleared between worlds
- **R5-34** `max_height` 0 in the species file crashes the colony's tick, and a species with a garden part and no garden numbers crashes the colony list
- **R5-35** Comments and notes that disagree with the code
- **R5-36** The "clear a piece" branches of shaping can never run
- **R5-37** Log lines at INFO level in normal play
- **R5-38** Reshaping "through a window" never bites one
- **R5-39** A termite in a spire's channel is buried when the piece is reshaped into a solid tip
- **R5-40** Small block leftovers
- **R5-41** Every nurse's "is there food" rebuilds the garden's cell list and reads every comb, and looks for the king by a scan for entities
- **R5-42** Small things in the garden
- **R5-43** A settled dead mound keeps every column of its wear for good, and the whole book is written at every save while any mound changes
- **R5-44** The "already put in" check of new land can never be reached
- **R5-45** A dead colony of new land is given its days since death as its age
- **R5-46** The dead works' list of "the nest, never filled" leaves out the side rooms
- **R5-48** The mound's allowance for a whole absence is paid at the head count on the day of return
- **R5-49** The bare patches catch up all in one tick on return
- **R5-51** Three places where the mound meets the player's own digging and building
- **R5-85** Small leftovers in the web's and the holes' books
- **R5-86** A closed hole stays shut by game time, the foraging hours run on the day clock
- **R5-89** The wood call measures every piece of dead wood in its ring every minute, known or not
- **R5-90** Two lists that must be kept in step by hand
- **R5-91** The savanna number records check no ranges, and some defaults in code differ from the file's sense
- **R5-92** Every gallery piece stores its whole way from the nest's shaft
- **R5-93** Filling a piece in reads the blocks beside each filled block with no loaded-land check
- **R5-94** The termites' fight clocks run at half the speed their names say
- **R5-95** Beyond 256 mud casts the wood eaten through is no longer "inside", so a big dead giant's far parts stop being eaten by day
- **R5-96** The grass's drying and regrowth have no socket for the shared season
- **R5-97** Comments that disagree with the code

**Round 6, the Matabele ants (not raids)** (`docs/reviews/full/round-06-matabele.md`)

- **R6-23** After each help call a limping ant stands 5 seconds more, because its "am I stuck" watch counts the call as being stuck
- **R6-24** A rescuer that is hurt itself keeps its patient, and can be picked up with it: three ants in a stack
- **R6-25** Small things in the goals' turns
- **R6-26** Every idle ant in the nest searches for callers and patients when nobody is hurt
- **R6-27** The sting's pain list is kept across worlds
- **R6-28** A homeless queen floods every near dead mound every 10 s, the taken ones too; the dead mound book only grows
- **R6-29** Small things in the pile and the nest
- **R6-30** The model lengths are written in two places
- **R6-31** What a worker loses on going into the numbers: its length, its scout memory
- **R6-32** Comments, notes and numbers that disagree with the code, and dead leftovers

**Round 7, the giant trees** (`docs/reviews/full/round-07-trees.md`)

- **R7-8** Dead shapes do the living tree's work again
- **R7-9** Small waste in busy places
- **R7-21** Data that is not checked
- **R7-22** The fall is drawn from the flat-ground shape
- **R7-23** Minecraft's trees in a small savanna are thinned by the grass
- **R7-25** Leftover and trial code, comments that no longer match
- **R7-34** Small block slips
- **R7-35** Do palm seedlings stand on their ground?
- **R7-36** Tree blocks: unused code, old comments, missing tests

**Round 8, the world** (`docs/reviews/full/round-08-world.md`)

- **R8-4** Pans and oxbows cut holes in tree crowns that stand in land made earlier
- **R8-5** The river bank's look depends on which chunk was made first
- **R8-6** The spawn search reads one row of columns from the wrong chunk
- **R8-8** A log line for every site, laid or not
- **R8-9** Two small leftovers between worlds
- **R8-13** A mound place reads 13 columns of ground before it asks which biome it is in
- **R8-15** The colonies' insects count as Minecraft's farm animals
- **R8-16** Algae can creep out of the savanna
- **R8-17** Notes that no longer match the code
- **R8-20** Small things

**Round 9, the river hunters** (`docs/reviews/full/round-09-river-hunters.md`)

- **R9-3** The guard goal searches for intruders when it has none to look for, and twice a turn when it runs
- **R9-4** Small things in the kit that add up or mislead
- **R9-11** A crocodile hit while afloat does not react, and a nest mother shot from afar stands still
- **R9-12** Small things in the crocodile
- **R9-14** Dung on land almost never happens
- **R9-20** Small things in the hippo
- **R9-26** Small things in the shark
- **R9-36** Small things in the otter
- **R9-43** Three small behaviours that do not end the way they should

**Round 10, the river's small life** (`docs/reviews/full/round-10-river-small-life.md`)

- **R10-3** The fly clouds' cap is written as 6 in one place and is 18
- **R10-6** Small things that disagree or are test-only
- **R10-7** Thirteen spawning groups of our own, each tried in every chunk every tick
- **R10-11** Frog and tadpole small things
- **R10-17** The snail's crawl and rest clips flicker (BUGS 250's likely cause)
- **R10-19** Crab and snail small things

**Round 11, the new raid code** (`docs/reviews/full/round-11-raids.md`)

- **R11-18** The way-home list's 5-minute timeout is covered by the 5-second sweep
- **R11-19** Work done more often than needed
- **R11-20** Small bookkeeping
- **R11-21** Comments and notes that disagree with the code

**Round 12, the animation engine** (`docs/reviews/full/round-12-animation-engine.md`)

- **R12-18** The joint-turn check reads the keys as straight lines and skips a loop's seam
- **R12-19** Small mismatches between what is judged and what is drawn
- **R12-29** Any edit to `termite_models.py` or `body_plan.py` reruns every insect's lab check
- **R12-30** The kit's cache is used by the monitor only; the newer makers rebuild every clip every run
- **R12-31** `quadruped_gait` lets the feet step at different ground speeds without a word
- **R12-33** The lab's catmull-rom curve is not GeckoLib 4.9.3's
- **R12-34** Small tidy-ups
- **R12-51** The frame-time meter re-sorts every frame of the launch each second
- **R12-56** Small miscounts in the one command's summary
- **R12-57** Two names for the camera's in-between time
- **R12-66** The film watch's "reload the move files" swaps the moves under live plays
- **R12-67** Client-only and removed-species code inside the framework's shared package
- **R12-69** The dragged tail does all its ground reading even when it has no say
- **R12-73** The hippo's climb-out paths are not one row a tick, and the move writer never checks
- **R12-77** The footage check's three moments test the same stride point twice
- **R12-78** A mistyped `--cycle` with no `--ref` is ignored, and a clip pattern passes the one-clip guard
- **R12-79** A failed footage check leaves the wrong video where the user looks
- **R12-80** The footage's housekeeping
- **R12-86** The summary does not apply the plan's rule exactly as written
- **R12-87** The hunt film's hold does not start where its comment says
- **R12-88** The turn report's edge cases
- **R12-104** The arc note stops just short of most clips' end, so the world check's tops are false
- **R12-105** The turn clips' swinging forelegs fall short of their aims, and the maker's report hides it
- **R12-106** The body plan's turns check is looser than the game's reader
- **R12-107** The steering twin is a hand copy of the Java, held together by numbers typed twice

**Round 13, the martial eagle** (`docs/reviews/full/round-13-eagle.md`)

- **R13-25** Where the eagle's cost sits
  - *Open:* to measure.
- **R13-27** When one of a pair dies, the other never takes a new mate
  - *Open:* on purpose: a step of its own.

## Tool faults (18)

Faults in the test and film tools, not in the game.

- **114** The side-by-side test run hangs after every server has finished, one server stuck saving its world as it shuts down
- **170** The guard film `r_crowd_space` (eight Matabele majors in a pen) comes out different on every launch again
- **295** Frozen, stepped films draw a clip's clock two ticks a picture while the body moves one
- **429** On the course the monitor, the bullfrog and the crocodiles stop short of where a scene sends them
- **435** The six walker guard scenes come out different on every launch
- **480** The monitor's, crocodile's and crab's walks have no walking speed written in their plans, so the tools cannot tell whether their feet slide.
- **487** The video maker's own check wrongly fails a good video of the busy lion hunt.
- **499** A typo in a film's shot list crashes the game instead of saying which line is wrong.
- **507** The animation strips sometimes draw red sliding lines under feet that are standing still; only the pictures are wrong.
- **557** The film checker reports false jumps when a buffalo or lion steps up or down a block; the game draws it smoothly.
- **560** A film tool fault: once, a film's pictures were taken while the game stood still; filmed again it was right.
- **564** A check tool fault: the clip checker's count missed legs inside the ground.
- **578** A viewer page fault: a bone moving sideways is drawn on the wrong side on the model pages; the game is right. Worked round on the spider's page.
- **586** The film-reading tool calls a spider's back feet in its burrow "sliding" when they are only stepping on the shaft's walls.
- **594** A film's first picture taken before its first `aim` camera has settled
- **642** a Minecraft test helper flips positions, so some of our game tests may check the wrong spot without failing.
- **R5-47** The new-land tests set a static fence and read the world's "last" things, the leak BUGS 363 traced a flake to *(code review; not started)*
- **R9-39** The mid-climb tests fail now and then because the monitor's own idle goals take it off the test's route (BUGS 255, 290, 292) *(code review; half fixed)*

## The code review so far

749 findings: 423 left (above), 326 done (below). The plan: `docs/plans/code-review.md`.

| Round | System | Found | Left | Done |
|---|---|---|---|---|
| 1 | the colony brain | 50 | 15 | 35 |
| 2 | the legs | 43 | 18 | 25 |
| 3 | the insect body | 45 | 31 | 14 |
| 4 | how bodies are drawn | 37 | 31 | 6 |
| 5 | the termites | 97 | 67 | 30 |
| 6 | the Matabele ants (not raids) | 33 | 22 | 11 |
| 7 | the giant trees | 36 | 15 | 21 |
| 8 | the world | 20 | 14 | 6 |
| 9 | the river hunters | 44 | 19 | 25 |
| 10 | the river's small life | 19 | 8 | 11 |
| 11 | the new raid code | 22 | 6 | 16 |
| 12 | the animation engine | 107 | 46 | 61 |
| 13 | the martial eagle | 32 | 3 | 29 |
| 14 | the land animals | 18 | 10 | 8 |
| 15 | the bees | 11 | 5 | 6 |
| 16 | the spider and small insects | 17 | 9 | 8 |
| 17 | the making of new land | 8 | 5 | 3 |
| 18 | trees, plants and blocks | 15 | 7 | 8 |
| 19 | drawing and sounds | 8 | 5 | 3 |
| 20 | the second, slower read | 87 | 87 | 0 |

**Done:** fixed, or found to be no bug after all (the grade is the review's own: A a player can meet it, B it would cost us, C a tidy-up; the number after it is its entry in `docs/BUGS.md`).

*Round 1, the colony brain*

- **R1-1** (A) A Matabele queen never lays while a player is near (BUGS 392)
- **R1-2** (A) A broken species file crashes the game while the log says "using the built-in numbers" (BUGS 387)
- **R1-3** (B) A young colony that once yielded to a neighbour yields again after one meeting
- **R1-4** (B) Some numbers in the species file have no range check, and a 0 crashes
- **R1-7** (A) The new-holes check reads a far food block in land that is not loaded (BUGS 390)
- **R1-8** (A) `ForagingHoles.isOpen` reads the block before it asks whether the land is loaded (BUGS 390)
- **R1-9** (A) "is anyone still outside" looks only 32 blocks round the nest (BUGS 393)
- **R1-10** (B) A colony with no food plants still scans about 2,400 columns every 5 seconds
- **R1-11** (B) Once a second every outside worker is compared with every plant
- **R1-12** (B) Each forager's plant search counts every claim for every plant
- **R1-13** (B) The store's room is judged in three places by three rules
- **R1-14** (B) A found plant far out is read with no load check once its finder is home (BUGS 390)
- **R1-16** (A) Every builder looking for work scans the whole nest for leaks (BUGS 394)
- **R1-17** (A) On return the nest ledger does a whole second's changes in one tick (BUGS 395)
- **R1-18** (A) Reading a cell's neighbours can load land that is not ready (BUGS 390)
- **R1-19** (A) A foraging tunnel not fitted to a hillside the first time is never fitted again (BUGS 391)
- **R1-20** (A) While no nest plan fits, the room planner runs on every call and a shaft is dug anyway (BUGS 396)
- **R1-21** (B) `nestCells` is rebuilt on every call (BUGS 394)
- **R1-22** (B) The catch-up digs the founders' chamber by weaker rules than the real diggers
- **R1-24** (C) `Nest.isEntranceOpen` reads the block before asking whether the land is ready (BUGS 390)
- **R1-26** (B) The far rule removes loaded insects without asking whether a player can see them
- **R1-27** (B) A colony that dies out while away is not ended until a player comes near
- **R1-28** (B) Folding an insect into the numbers loses a species load it carries
- **R1-29** (B) An insect frozen while its colony is here waits in limbo
- **R1-30** (B) One colony that fails to load wipes every colony of the dimension (BUGS 387)
- **R1-35** (A) Sleeping in a bed takes the termites' foraging night away, while their hunger runs on (BUGS 397)
- **R1-36** (B) Builder numbers do nothing near a player and bank work without end while away (BUGS 398)
- **R1-37** (B) All the numbers of a caste share one meal minute
- **R1-42** (A) One typo in a species file empties every colony of the world (R1-2 and R1-30 joined) (BUGS 387)
- **R1-43** (A) An insect already folded into the numbers is folded a second time (BUGS 388)
- **R1-44** (A) Every autosave and every pause rebuilds and copies every colony's whole record
- **R1-45** (A) A minor that comes out when a number scout is shown goes back into the numbers, but its body stays (BUGS 389)
- **R1-46** (B) A colony whose queen cannot be found is skipped for ever while near
- **R1-47** (B) More reads one step past the guarded cell, and on a list up to 5 seconds old (BUGS 390)
- **R1-48** (B) The "no route to this food" memory is not saved

*Round 2, the legs*

- **R2-1** (B) The legs never remember a failed search, so every mind must bring its own retry clock (BUGS 400)
- **R2-2** (B) Three new plans are all a walk gets, however far it got, and nobody hears the give-up (BUGS 404)
- **R2-3** (B) An insect falling more than 12 blocks beside a wall is taken for "shut in" and snapped onto the wall (BUGS 403)
- **R2-7** (C) `mayHaveGoal` asks the mind's test about twice as often as it needs
- **R2-8** (B) The standing shuffle's search for a free spot can run every tick for good (BUGS 405)
- **R2-9** (B) The stuck clock counts polite waiting, so a walker in a jam plans again and gives up (BUGS 404, 409)
- **R2-11** (C) The "no mouth any more" checks in the mouth moves can never fire, and would do the wrong thing
- **R2-14** (C) `unsqueeze` can divide by a column width of 0
- **R2-17** (B) One search reads the same blocks 50 to 60 times per step (BUGS 399)
- **R2-19** (B) A tunnel window sealed in front of an insect is not seen by the every-tick check (BUGS 407)
- **R2-20** (B) A goal cell with nothing to hold in it is searched to the cap (BUGS 399)
- **R2-21** (B) Common part-blocks are neither ground nor passable (BUGS 412)
- **R2-22** (B) Two static maps keep a closed world in memory (BUGS 406)
- **R2-24** (C) Comments that disagree with the code
- **R2-28** (A) A frozen insect on a wall slides down it and is drawn as climbing (BUGS 402, 410)
- **R2-30** (B) Nothing can knock an insect off a wall, and nowhere says that is meant (BUGS 413)
- **R2-31** (C) Every insect pushes the mobs round it every tick, though nothing can push it
- **R2-32** (C) `AntMoveControl` turns to face east when the point is straight above or below
- **R2-33** (C) "stepped up close" outlives `stop()` *Not a bug after all.*
- **R2-37** (A) Five goals ask the legs for a route on every tick after "no way" (BUGS 400)
- **R2-38** (A) An insect on a path block, on farmland or in a pond with a low bank can never plan a route again (BUGS 401, 411, 412, 415)
- **R2-40** (B) The "no foothold in reach, no search" shortcut helps one caller only
- **R2-41** (B) Saving an insect that is walking a wall reads the world and loses its hold
- **R2-42** (B) Four tests of "is this a doorway for this insect"
- **R2-43** (B) Knocked into a cell near its route, an insect finds out only after 6 seconds (BUGS 413)

*Round 3, the insect body*

- **R3-11** (B) A walk that found no route is searched again on every goal tick
- **R3-12** (B) Termite nurses at the queen never clean themselves or groom anyone
- **R3-13** (B) Termite workers no longer hang from the ceilings
- **R3-18** (A) A paralysed nestmate eaten on the comb stays in the colony's headcount for ever
- **R3-19** (B) `DigGoal` can start with a body in the jaws, and its first bite throws the body away
- **R3-22** (B) Two goals read their target block every tick without asking whether its land is loaded
- **R3-23** (B) An idle nurse's search for a hungry young one costs three mob searches and never waits
- **R3-24** (B) Sealing a hole searches for a route at least twice, and once per unreachable nearer spot
- **R3-31** (A) In a colony without a queen, a worker holding food for her starts and stops `FeedQueenGoal` for ever and stands like a statue
- **R3-32** (B) `closeIn`'s one-second "no nearer" clock never runs for the goals that use it
- **R3-35** (B) `RescueGoal` has no claim on the caller, every free nestmate sets off for the same hurt ant
- **R3-37** (A) A player who keeps walking is almost never stung
- **R3-38** (A) A hurt ant that goes into the numbers comes back whole
- **R3-39** (B) Held cells are never cleared away, so "any held?" stays yes and the old world is kept

*Round 4, how bodies are drawn*

- **R4-1** (A) A screen that guesses "missed" never takes the server's "gripped", so a lioness is drawn standing on the ground while the buffalo carries her off
- **R4-12** (A) A reed or a hippo grass mat that the server marks "pushed" but the client gives no spring is drawn by nobody: it vanishes
- **R4-23** (A) A crocodile, a Nile monitor and an otter vanish at the screen's edge while most of their body is still in view
- **R4-24** (A) A player or animal held by a crocodile gets a shadow stood on edge (and spun round in the death roll)
- **R4-25** (A) On a slow or stalling server the crocodile's death roll jumps back, and a held player's view spins back with it
- **R4-26** (B) A GeckoLib animal held by a crocodile is never turned with the roll, laid along or made to struggle

*Round 5, the termites*

- **R5-1** (A) Asking a far mound for its stage or its cells still grows its whole plan on the game's own thread, a freeze of one to two seconds a mound
- **R5-2** (A) While a colony is away its fungus garden only "sees" the comb left over after eating, so nodules stop growing, the young starve and then the queen
- **R5-3** (A) Mound soil sets and dries only on Minecraft's random ticks, so it stands still near a spectator, while the colony is away, and at random tick speed 0
- **R5-4** (A) Shaping hands every builder only the one lowest job; when no termite can reach that one from inside, no termite carves or reshapes anything
- **R5-5** (A) A window a builder bites in a tunnel stays open for ever if the builder dies, is folded into the numbers, or its land unloads while it works through it
- **R5-6** (A) Dead mounds are worn right at the edge of loaded land with only each block's own chunk checked, and every change makes Minecraft read the blocks beside it, which loads the next chunk on the spot
- **R5-8** (A) The soil carrier walks by its own rules, with up to 12 route searches in one tick and no cheap "no way there"
- **R5-14** (B) The colony's food count and the comb in the world are two truths that drift apart, and nothing brings them back together
- **R5-19** (B) Dead mounds count their days on the day clock, everything else on game time, so `/time set day` stops every dead mound from rotting and wearing
- **R5-20** (B) When a termite colony dies, the bare earth round its holes stays bare for good
- **R5-21** (B) The nest of a mound of new land is dug through water and lava, which the termites themselves never do
- **R5-23** (B) The wear a dead mound owes from a long absence is paid in front of the returning player, 256 blocks at a stroke, each with its breaking sound
- **R5-24** (B) A colony that dies out while away leaves no dead mound until a player comes near, and counts as living until then
- **R5-50** (C) Two block reads with no loaded-land check, reachable today only by the kill command
- **R5-52** (A) A night skipped with `/time set day`, or a day clock that stands still, takes the termites' foraging, and the fix for the slept night does not see it
- **R5-53** (A) Eaten dry grass grows back green and only dries on Minecraft's random ticks, so near a spectator, and far from every player, a colony's grass never becomes food again
- **R5-54** (A) One gallery block the termites cannot dig stops the whole web from growing, for good
- **R5-55** (A) A termite alarm never ends while one living enemy insect stays within 4 blocks of it, and it walks along with that enemy
- **R5-56** (A) Workers in a raided feeding gallery do not run down it, because three rules disagree on what "safe inside" means (BUGS 361, 452, 483)
- **R5-57** (A) The minors take every real soldier place first, so at night beside a full colony, and whenever a raid's drumming reaches the nest, every real major is sent into the numbers
- **R5-58** (A) A creature in a gallery puts the hidden termites back, and they go under again on the very next tick, so they blink and slip past it unseen
- **R5-59** (A) Beside a grown colony the "new holes to food" check, with up to 6 route searches, runs every second instead of every 10 seconds
- **R5-60** (B) "it rains" is judged two ways along the same night, and in a savanna the two never agree
- **R5-61** (B) The night's holes bind the counted foragers but not the real ones, so the watched colony and the unwatched one forage by two rules
- **R5-63** (B) The night's holes are opened last, one at a time, from one fixed list
- **R5-64** (B) By day the colony's record names where termites could feed, not where any termite is, and the raid stands termites also in cells no raider can get at
- **R5-65** (B) The raid reads the termites' alarm as "they have given this spot up"
- **R5-69** (B) Termite soldiers never starve and never die of age, so a colony whose workers are all gone lives on for ever as a handful of soldiers
- **R5-75** (B) The feeding-spot and gallery numbers were set for colonies of 600 to 700 workers and not looked at again when the cap became 200 (BUGS 478)
- **R5-80** (B) Mud crust, mud casts, pulp heaps and termite remains age and crumble only on random ticks, so near a spectator they stand still for good

*Round 6, the Matabele ants (not raids)*

- **R6-1** (A) A second player joining over LAN, or anyone on a server, is thrown out (or crashes) when a Matabele worker comes into view
- **R6-2** (A) A Matabele colony whose workers all die keeps its queen for ever, and its dead mound stays taken
- **R6-3** (A) A major with a fresh wound, or badly wounded, is sent out scouting alone
- **R6-5** (B) A limping ant stops to call for helpers who can never come
- **R6-6** (B) The nest's defence calls out the wounded first, and ants carrying a hurt nestmate or carried themselves (BUGS 173)
- **R6-7** (B) "is this ant fit and free" is judged in nine places by nine different rules
- **R6-8** (B) "busy with a chore" leaves out wound care and rescue, so the ants tending the wounded are the first taken for a raid
- **R6-10** (B) Out of a raid column any nestmate carries any hurt ant; the size rule lives only in the raid
- **R6-14** (B) A misspelt key or section in the species file quietly uses a number nobody chose, or switches a whole system off
- **R6-20** (B) One block a player puts anywhere in the chimney hides every room of the nest
- **R6-21** (B) R1-28's Matabele side: which carriers lose their termites in a fold, and a meal that folds in as a whole new termite

*Round 7, the giant trees*

- **R7-1** (A) Catching up on missed days counts the ground under the whole crown once for every missed day (BUGS 339)
- **R7-2** (B) The once-a-second walk looks at every tree in the world, and always starts from the same end
- **R7-4** (B) A storm breaking a hollow tree works out three shapes on the server's own thread
- **R7-7** (B) Four shape stores are never emptied
- **R7-10** (A) "Char, never vanish" against "brown leaves burn away": a fire can eat a living crown (BUGS 340)
- **R7-11** (A) A falling tree breaks through a termite mound (BUGS 341)
- **R7-12** (B) Lightning takes big trees faster than old age
- **R7-13** (B) Seedlings after rain fill the savanna in
- **R7-14** (B) Termites hollow baobabs, which nobody decided
- **R7-15** (A) New land's trees can miss the tree book (BUGS 342)
- **R7-16** (A) A rot-killed log on a slope leaves wood hanging (BUGS 343)
- **R7-17** (A) A dead sapling leaves a stick sunk in the ground (BUGS 344)
- **R7-18** (B) One bad record empties the tree book
- **R7-19** (B) A fallen log's record never ends
- **R7-20** (B) Felling checks the foot's chunk only
- **R7-27** (A) Every fig branch is a full cube (BUGS 345)
- **R7-28** (A) Shears on a fruit bunch: endless fruit (BUGS 346)
- **R7-29** (A) Animals do not know thorny twigs hurt (BUGS 347)
- **R7-30** (B) The river animals' ground finder stops on top of a crown
- **R7-31** (B) A cut tree's crown hangs for good
- **R7-32** (B) Fruit stands still when nobody is near

*Round 8, the world*

- **R8-1** (B) River sites are remembered by the seed alone
- **R8-2** (A) A 129-block search for animals on every spawn try *Not a bug after all.*
- **R8-10** (B) The flat savannas replace eleven of Minecraft's own land files *Not a bug after all.*
- **R8-11** (A) Mounds of new land are lost when the game is left, and can turn up in the next world (BUGS 321)
- **R8-14** (B) The mud's own wetness rule undoes the pattern the world maker lays
- **R8-18** (A) Ravines and caves still come into the savanna along its rivers (BUGS 322)

*Round 9, the river hunters*

- **R9-1** (A) A courting animal whose suitor dies or leaves the loaded land is "taken" for good (BUGS 323)
- **R9-5** (A) The crocodile hunts the player's own animals: tamed horses, donkeys, llamas, name-tagged and leashed stock (BUGS 324)
- **R9-6** (A) In Peaceful the crocodile still seizes the player and holds them through twelve rolls (BUGS 325)
- **R9-7** (B) A crocodile whose basking spot lies beside a hippo swims to it and turns away, again and again
- **R9-10** (B) A mother taken from her nest reads the nest's land wherever it is
- **R9-13** (B) The warning yawn is remembered per hippo, not per visitor: the second one is bitten unwarned
- **R9-15** (B) A hippo shot from more than 16 blocks never answers
- **R9-16** (B) Two "nothing found" searches with no wait after them
- **R9-17** (B) The pool's water is read with no check that its land is loaded
- **R9-21** (B) A shark's hunt hangs still for up to 45 seconds
- **R9-22** (B) Only the three nearest fish are tried, so a school on the shelf hides every fish behind it
- **R9-24** (B) A shark hit from the bank or from a boat does nothing
- **R9-25** (B) The catfish plans a new route every tick once its route has run out short of its prey
- **R9-27** (A) A catch in the jaws is saved with the otter, but the otter forgets it: after a reload it is stuck at the snout for good (BUGS 326)
- **R9-28** (A) Carrying a catch has no time limit: with no bank in reach the otter floats on the spot with it for ever (BUGS 327)
- **R9-29** (A) Only the otter that started a game of play can end it: if that one is killed or vanishes mid-game the other stands in the game for good (BUGS 328)
- **R9-30** (A) The otter is the only river animal Minecraft may remove 32 blocks from the player: they vanish one at a time (BUGS 329)
- **R9-31** (B) While an otter on screen holds a crab or a frog, the game reads and parses a file from the mod's jar twice every frame
- **R9-32** (B) A hunt that gives up takes the same prey again half a second later
- **R9-33** (B) A cornered otter plans its escape again every time it is asked
- **R9-34** (B) Harm with no attacker does not make an otter run, and it wipes the fright of the otters near it
- **R9-37** (A) A staged move that is stopped on its very first tick freezes the monitor in place, and starts again every tick (BUGS 330)
- **R9-38** (A) The walk into the water is cut short for 7 monitors in 8 (BUGS 331)
- **R9-40** (B) After a reload, and from its spawn until its first swim, nothing keeps a monitor near its water
- **R9-41** (B) The monitor never counts its life clock (nor does the hippo); the kit leaves that to each animal to remember (BUGS 335)

*Round 10, the river's small life*

- **R10-1** (A) The world's spawner and breeding fight for the same places, and the spawner wins (BUGS 337)
- **R10-2** (B) A mate that dies or unloads in the middle of courtship leaves its partner "taken" for good (BUGS 323)
- **R10-4** (B) Catfish eggs are eaten long before they can hatch
- **R10-5** (B) River algae spreads into any shallow water, with nothing to stop it
- **R10-8** (A) A bullfrog climbing out of the water can be left hanging with no gravity, for good (BUGS 333)
- **R10-9** (A) Every tadpole tells every player its age every tick (BUGS 334)
- **R10-12** (A) Crabs, snails and catfish never grow up and breed only once in their lives (BUGS 335)
- **R10-13** (A) A crab's meal does not count when the food ends at the first bite (BUGS 336)
- **R10-14** (B) The crab's 20-second limit on threatening does nothing
- **R10-15** (B) Asking for a new path every tick to a spot that cannot be reached
- **R10-16** (B) Snail eggs within a crab's reach never hatch

*Round 11, the new raid code*

- **R11-1** (A) A scout setting out reads blocks in land that is not loaded (BUGS 316)
- **R11-2** (A) The scout searches for a route every tick when it has no way (BUGS 317)
- **R11-3** (A) The attack's "quiet" rule is kept awake by a termite nobody can reach (BUGS 318)
- **R11-4** (A) A raid the player is watching is folded into numbers when the nest's chunk unloads (BUGS 319)
- **R11-5** (A) A raid as numbers takes real termites beside the player, with no ant in sight (BUGS 320)
- **R11-6** (B) Two judges of "termites here": the scout counts soldiers, the raid does not
- **R11-7** (B) A raid shown again after going to numbers bunches as a hollow ring
- **R11-8** (B) A raider called back by the leash may never fight again
- **R11-9** (B) The raid's size is never lowered for real ants that leave it
- **R11-10** (B) A raid shown "in the nest" from the halt, attack or regroup starts over
- **R11-11** (B) In the colony's away grace minute nobody steps the raid
- **R11-12** (B) A scout drafted to defend the nest stalls the whole march
- **R11-13** (B) A waiting find whose land does not tick stops all scouting until it fades
- **R11-14** (B) A waiting find writes a diary line every second outside the raid hours
- **R11-15** (B) A find on its way home is lost on a reload *Not a bug after all.*
- **R11-16** (B) `Scouts.mayScout` lets any ant on the out list through unchecked

*Round 12, the animation engine*

- **R12-1** (A) A walk's planted feet are never judged for hanging, and a walk foot that never touches the ground raises no flag
- **R12-2** (A) Most of the checker's findings never say FLAGGED, and a jump (a pop) is never judged at all, so the summary the rule book reads counts none of them (BUGS 428)
- **R12-3** (B) Clip_check always exits 0, whatever it finds
- **R12-4** (A) A part spun a whole turn at a clip change passes the blend check on any animal with a blend of 4 ticks or more (BUGS 427)
- **R12-5** (B) The corner of a step or bank can sink into a box unseen, offline and in both game checks
- **R12-7** (B) "jaw to the hide" measures the nearest box of the prey, not the spot, so a jaw 2.6 px off its spot reads 0.0
- **R12-8** (B) The pair check takes 75 s for one holder and prey
- **R12-9** (B) A bone the new clip does not move goes home over GeckoLib's 5-tick reset, not the blend
- **R12-10** (B) The blend length is read from the Java by a pattern that misses three animals and every blend changed while playing
- **R12-11** (B) The picture drawn for a flagged clip change shows a different moment from the one flagged
- **R12-13** (B) A spot table can be behind its plan or the posing code and `--check` still passes
- **R12-14** (B) Names in a plan's "checks" are never checked, and a misspelt one silently switches its check off
- **R12-15** (B) Clip_check redoes every clip on every run; the monitor takes about 9 minutes
- **R12-16** (B) Pair_report names the lion's strike clips and reads the jaw from another section of the plan
- **R12-17** (C) Pair_report's "a tick" numbers mix in the in-between time
- **R12-20** (A) The lab's floor sinks with the lowest foot, so feet pushed into the ground are never reported (BUGS 426)
- **R12-21** (B) The loop-seam and snap checks read only rotations; a position or scale jump at the loop passes
- **R12-23** (B) The lab's sizes and speeds are its own hand-typed tables, not the game's
- **R12-24** (B) A standing clip's sliding foot is only a note, so the summary says "0 problem(s)"
- **R12-27** (B) The kit returns a miss but every newer maker throws it away
- **R12-28** (B) The kit's clip cache leaves out the data files a maker reads, so a changed outline keeps old clips
- **R12-32** (B) Whether a clip loops is decided twice, by the Java and by the file, and the tools read only the file
- **R12-35** (A) Verify_animal says "passed" for an animal it never filmed in the game
- **R12-36** (A) A game crash during the films is not a hard failure
- **R12-37** (A) A course scene with no recording, or almost none, reads as "nothing found"
- **R12-38** (A) Nothing checks that the animal did what the scene asked, and the game's own warnings are never read (BUGS 429)
- **R12-39** (B) The guard films' headline says "ALL CHECKS PASS" with every picture changed
- **R12-40** (A) A finding at an approved picture is let through however much worse it is
- **R12-41** (A) The camera's jump check cannot see a pop that repeats
- **R12-42** (A) The watch mode films old spot tables and old body plans after they change
- **R12-43** (B) "frames N" does nothing for animals: N identical pictures a tick
- **R12-44** (B) The camera's jump check measures "per tick" wrongly in three cases
- **R12-45** (B) A fish held in a mouth is checked and recorded at the wrong place
- **R12-46** (B) Two films at once, an open watch session, and no timeout
- **R12-47** (B) The frame watch runs in every player's game and samples the drawing thread
- **R12-48** (B) The recorder writes the blocks only round where each animal was first drawn
- **R12-49** (B) Insects in a running scene are drawn at a stale in-between time
- **R12-50** (B) A frame film whose checks saw no animal is still "ok"
- **R12-52** (C) A contact sheet of one burst swallows another burst that starts with the same name
- **R12-53** (C) `film.sh` waits "successfully" after a failed reload
- **R12-54** (C) The step marker turns every chat system message into text in normal play
- **R12-55** (C) The report key's picture can be moved while it is still being written
- **R12-58** (A) After a step down the otter skates on about a block with its legs frozen (a move's "rest" keeps moving) (BUGS 432)
- **R12-59** (A) An animal seen mid-move is first drawn at the move's start, then jumps to where it really is
- **R12-60** (A) A Nile monitor more than 48 blocks away pops a block up or down on every move
- **R12-61** (A) When the server runs slow, moves on screen rewind (BUGS 380, 432)
- **R12-62** (B) The animals' clip player drops the bit past a loop's end each time round (the insects' player was written to fix exactly this)
- **R12-63** (B) An otter holding a crab or frog reads and parses a body plan file twice every frame
- **R12-64** (B) A lioness's throat hold and hold-down bite on a clock the drawn clip does not keep *Not a bug after all.*
- **R12-68** (C) A missing spot table is silently no table
- **R12-70** (A) The monitor's drawn leg fold turns its right hind foot the wrong way (a Java copy of the swim pose, "kept in step by hand", is out of step)
- **R12-71** (A) The spot tables and the pair check never see what the game draws on top of the clips, so a throat hold bites the air with every check green
- **R12-72** (B) The move files have no staleness check (the spot tables do), and their unit test reads only the monitor's
- **R12-74** (A) Every Motion Studio video holds its moments unevenly, a stutter the game does not have
- **R12-81** (A) The turn report's speeds and turn rates are taken per picture, not per tick of time, so its start and stop numbers are wrong (BUGS 486)
- **R12-82** (B) A strike's start or stop is counted as a gait's
- **R12-89** (A) The gentle turns' offline check cannot fail: it passes the old pivot with feet sliding 6.5 px a tick (BUGS 528)
- **R12-90** (B) On a sharp corner the turn clip turns only about 60 degrees and swings her 3 to 4 blocks wide (BUGS 528)
- **R12-91** (B) A walking lioness now and then loops round a route point she never reached
- **R12-92** (B) Any tick off the ground ends the turn and the steering
- **R12-93** (B) A turn clip's straight tail holds her off her route, and the server steers while screens still draw it

*Round 13, the martial eagle*

- **R13-1** (A) No pair laid with new land knows its mate, so none ever lays an egg
- **R13-2** (A) An eagle that loses its nest while carrying a stick keeps it for good and never hunts again
- **R13-3** (A) The nest is given up for good when its way in is judged while part of that land is not loaded
- **R13-4** (A) After `/time set`, every eagle that has eaten stops hunting for as many days as the world had run
- **R13-5** (B) When an eagle tree falls, is cut or burns, its nest and egg stay floating in the air
- **R13-6** (B) Both eagles of a pair perch on the very same block, drawn inside each other
- **R13-7** (B) Both birds of a pair land on the same spot on the nest (BUGS 539)
- **R13-8** (B) The eagle snaps between its crown perch and its nest at the end of a landing
- **R13-9** (B) A catch cut short on the ground floats up on the climb clip, with no takeoff
- **R13-10** (B) Flushed by a player, it comes straight back and is flushed again, over and over
- **R13-11** (B) Whether the hare hears the stoop is a dice roll, against the project's rule
- **R13-12** (B) Flight that is not planned is blind to blocks near the ground (BUGS 539, 682)
- **R13-13** (B) An eagle never leaves its tree, so once the tree is down it lives on the ground (BUGS 540)
- **R13-14** (B) A young eagle leaving home vanishes in front of a spectator
- **R13-15** (B) The sticks the eagles can reach run out
- **R13-16** (C) A hunt pushed aside by a stick trip leaves an old target that is stooped on later with no checks
- **R13-17** (C) Landing on its perch can "gather" a stick lying far away
- **R13-18** (C) Its own mate counts as a rival in sight for calls
- **R13-19** (C) A spectator near the hare spoils the catch
- **R13-20** (C) Saved mid-meal, the taken hare plays its death again and vanishes
- **R13-21** (C) Shells sink into an old nest after his top-up to step 32
- **R13-22** (C) A trip's claim is not saved, so after a reload her lining tuft can be built in as step 32
- **R13-23** (C) The two birds can claim the same step for up to a second
- **R13-24** (C) A few block reads can load land on the game's own thread
- **R13-26** (C) Eagles are denser than their notes say (BUGS 538)
- **R13-28** (C) A nest drops 4 to 8 sticks at any build
- **R13-30** (C) She gets off the nest for his hare only when he comes within 32 blocks, and his wait can keep him farther
- **R13-31** (C) Two of step 6's marks outlive a flush or a hit
- **R13-32** (C) The chick's hare is taken away by Minecraft's far-off rule

*Round 14, the land animals*

- **R14-1** (A) A gemsbok leader, or one alone, that is calm in water never leaves it, and its herd stays with it
- **R14-2** (B) In water over 0.4 deep an impala's own goals are cut off again and again (the warthog's BUGS 646, still in the impala)
- **R14-3** (B) Piglets without their mother dive into the burrow and walk straight back out to the danger, over and over; at night they stand awake at its mouth
- **R14-4** (B) A warthog that cannot reach its burrow runs (or stands trying) without end
- **R14-5** (B) A grown warthog coming from the east or south gives up at the edge of its wallow or water
- **R14-6** (B) A warthog far from home loads its burrow's land from disk every second
- **R14-7** (B) A tortoise that sees grass or fruit it cannot reach stands staring at it and plans routes non-stop
- **R14-8** (B) After a flight the python takes up its old rest wherever the flight ended, even afloat in the river

*Round 15, the bees*

- **R15-1** (A) After `/time set day` the hives stop swarming, stop looking for flowers and stop leaving, for as many days as the world had run
- **R15-2** (A) Hives laid in the last moments before the game is left never get a page: a dead hive for good
- **R15-3** (A) A calm swarm in the air when its land goes out of memory can crash the world, or break "Save and Quit"
- **R15-4** (A) Break the wood over a comb during its warning and 20 bees follow you with no end
- **R15-5** (B) A hive's daily look counts land that is not loaded as land with no flowers, and all the days you were away are lived on that number
- **R15-6** (B) A swarm in the air is lost on save and quit; its "settles by the sums" never runs

*Round 16, the spider and small insects*

- **R16-1** (A) A locust or beetle saved in mid-flight hangs in the air for good after the world is loaded
- **R16-2** (B) One block or a little water over the hole for a second and the spider loses its burrow for good, by day shut in under the ground
- **R16-3** (B) With `/time set`, the spider thinks it is still the same night and does not go out again
- **R16-4** (B) A flight with no way there costs a full route search, up to 12 in one tick, and some are asked again every few seconds
- **R16-5** (B) A moth that cannot reach the nearest open flower never tries any other food
- **R16-6** (B) A moth resting on a trunk stays hanging in the air when the trunk is cut
- **R16-7** (B) A locust or beetle killed as it crouches to take off flies away dead
- **R16-8** (B) An insect whose nearest plant or bush cannot be reached stands there all day and plans a route every tick

*Round 17, the making of new land*

- **R17-1** (B) A fig's cave roots stand as a bare pole in the open air, up to 17 blocks high, before a grotto's mouth
- **R17-2** (B) A cavern is set at the lowest ground round it and the land is never let down to it, so its rim lies buried and its way out ends at a wall
- **R17-3** (B) It never rains on the rocky steppe's rivers, while it pours on both banks

*Round 18, trees, plants and blocks*

- **R18-1** (A) Chopping an umbrella thorn or camel thorn gives nothing at all, and an axe is no faster than a hand
- **R18-2** (A) The first chop through a small tree's trunk shatters it instead of felling it, and a whole log appears out of nothing later
- **R18-3** (A) Build on the spot of a cleared new-land tree and the tree comes back as a ghost that falls on the house
- **R18-4** (B) Animals plan their routes straight through trees made of cubes
- **R18-5** (B) A very young acacia chopped at its stem leaves its little crown hanging in the air
- **R18-6** (B) A seedling planted where a felled tree stood never grows
- **R18-7** (B) Boughs chopped off before the tree falls are back on the fallen log, so their wood comes twice
- **R18-8** (B) The seeds of the flats' three plants put down a grown plant at once, and the creative list's grown plant puts down a sprout

*Round 19, drawing and sounds*

- **R19-1** (B) The wind of the rocky steppe is heard deep underground
- **R19-2** (B) After a resource reload, falling leaves, falls' foam and spray, shimmer, ripples and midges come back thin or not at all
- **R19-3** (B) The lump in a feeding rock python is wide but never tall

## Check these

- Review status line not read clearly (counted as half fixed; add a clearer line): R20-17: says it is the user's call but has no '**Your call (date):**' line
