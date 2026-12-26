# How we make an animation

Written 22 December 2026 from the day four sessions made the hunting animations, and from what the user said when they saw them. Every
session that makes or changes an animation reads this first, whoever makes it.

> **Real story, whole body, clear picture.**
> Start from something true and amazing the animal does. Let the whole body do it. Pause it anywhere and anyone can tell what is happening.

The user's own words for the spirit of it: "take your time 0 rush were making art be patient and think like a creative than just a pure coder".

**What happens is what normally happens; the exciting part is how it is animated** (the user, 22 December, of a hare that climbed on a python,
met it nose to nose and was tossed like popcorn: "the events to transpire the animation are unrealsitc and rare"). The game plays a scene
every time, so its events must be the ones you would expect to see most times. A cartoon touch in the acting is fine. Drama comes from
stillness, speed, weight, fear and a near escape, not from one lucky accident after another.

## The bar

| Scene | What the user said | Why it works |
|---|---|---|
| [The lioness catches an impala](pictures/lioness-impala.jpg) | "HOLY wow that is insanely good!" | It leaps at the very thing it did not see; she takes it out of the air and goes over with it; it nearly gets away |
| [Two hyenas, one leg of meat](pictures/hyena-tug.jpg) | "perfect" | Each pull moves the other one; the lead changes; the loser is a person you know |
| The hyena's bite at full gallop | "perfect" | The leg drags her, not she the leg; it tears loose and she wants it again |
| The cheetah panting | "really good genuinely wow that impressed me" | It falls apart in pieces and wins itself back in pieces, for a reason |

And the one that missed: [the gemsbok pulled down by nobody](pictures/gemsbok-alone.jpg), "the model just twisted badly and was unnatural". It
was made alone, to be glued to any hunter later. Its trunk was one stiff block, so the neck and legs had to do all the acting.

## First: how big is the job?

- **A scene, or anything a player would stop to watch** (a hunt, a fight, play, a meal): the whole path below, in a session of its own.
- **A small clip** (a step up, a turn, an ear): the story in one sentence, one maker, one critic with fresh eyes, the checks, the film. No
  rivals. The whole path is dear: the four sessions ran about two hours each for one to three scenes, with 15 to 50 helper runs, and hit the
  week's limit. One or two such sessions at a time is the normal pace.

## Before the first pose

1. **Can this body do it?** The trunk needs a joint behind the shoulders and one before the hips. Without them, split it first and prove
   that every old clip plays exactly the same (`tools/gemsbok_trunk.py` did).
2. **Everyone in the scene is animated together**, on one stage. Each hunter and prey get a scene of their own; pack hunters come as a
   pack. Never a "caught" clip made alone.
3. **A pose kit in body language**, not bone angles: where the head looks in the world, where each foot stands, what the teeth hold. What is
   held is pinned, and the body hangs from it, so a bite never slides.

## The path

1. **Look at the real animal.** `python tools/ref_fetch.py "<scientific name>"` brings photos and free videos; hunts and other rare moments are
   mostly on YouTube (in the browser pane, muted first, never downloaded). Read a video's real frames with `tools/ref_sheet.py`. Much footage is
   slowed down and does not say so: the order and the share of the stride come from the video, its length in seconds from a source on the animal.
   For a walk or a run that source is `python tools/real_strides.py <animal> --pace <blocks a second>`: the seconds a real stride takes beside what a
   player sees of ours (the game speeds a clip up and down, so the clip's own length says nothing), and `--order` shows which foot our walks set down
   after which. A walk is left hind, left fore, right hind, right fore. In every maker's `phases` a foot comes down at 1 minus its number.
   Take the idea, the order of events, the weight and the real timing. Do not copy every small movement: that is what turned twisted on box models. Timing and
   acting may bend the facts, the events may not.
2. **Write the story** in a few sentences. What should the watcher feel? Who wants what? When does it nearly go wrong? How does it end? Then ask
   of each event: would this happen in most hunts of this animal? If not, take it out. What makes the scene its own is this hunter's real way.
3. **Three rivals, each alone, each with another way in:** the hunter's (or main animal's) story; the prey's (or the other's); the weight and the
   ground. Each brings five or six key poses as pictures, in colour and in plain black, and redoes them until every black shape reads.
4. **Choose one as the ground, and give it single moments from the others.** Mixing them by halves gives mush. Write down why.
5. **One maker, the session itself,** animates all of it: big shapes, then weight, then faces, then the little things.
6. **Three critics who see only pictures.** One gets a strip of black shapes and nothing else, and tells the story back. One judges weight and
   timing. One hunts what is stiff, fake or broken. They mark each point *fault* (anyone would see it) or *taste*. Check that feet and ground are in the picture.
7. **Show the user the first whole version,** marked "not finished", and work on without waiting. In all four
   sessions the user named in one sentence what the checks and critics had let through: the paw, the bone in the mouth, the hind
   leg, "a bit much". The earlier that sentence comes, the less has to be made again.
8. **Go round again** until the critics only have taste left. The user's word beats every critic's. The same fault after two tries means
   the idea is wrong, not the numbers: say what it assumed and find another.
9. **Look close up** (below), run the checks, show the finished film.

## What makes it alive

- **The body starts, the rest follows.** Trunk first, then neck, legs, tail. Each part on its own timing, never all on one beat.
- **They are joined.** One jerks, and the other's shoulders, back and feet answer a moment later.
- **Weight.** A fall is fastest just before it lands. Legs give way one after another. A tired or heavy animal never bounces.
- **Uneven time.** Bursts and pauses; tugs, kicks and gulps of different sizes. Equal steps look like a machine.
- **A cause for everything,** and something that turns the story: a sound, a slip, a foot lifted at the wrong moment.
- **The face tells it first:** ears, eyes and jaw show fear, hunger or relief just before the body moves. A look back while fleeing.
- **Stillness is chosen.** A dead still beat before a joke or a strike. In a long hold she breathes, braces a foot, her tail moves.
- **An end.** What does it do when it is over? That is often what people remember.

## What spoils it

- A chain of rare accidents. An odd event the user likes becomes a second, rare scene beside the normal one, with its own reason to play.
- Bodies tangled in each other. Keep them an arm's length apart, joined by one clear hold.
- Legs sprawled in four directions, a neck wrung round, a leg whirling. Legs stay under the body or neatly folded.
- Acting that is too much. Big is not the same as good; simple and clean is Minecraft.
- Jumping to the other extreme after a note. "Too twisted" did not mean "make it a joke": mend what was named and keep the rest.
- A point the watcher cannot see: nobody can tell that a mouth shut on meat is laughing.
- Blood or gore beyond what the game already shows.

## The close look (the checker cannot see these)

- Every mouth that holds something, from both sides and from below: nothing comes out through a cheek, a nose or a throat.
- Every paw that holds: pads to the hide, not to the sky.
- Horns, ears and tails as heads pass each other. Hind legs of anybody lying on its back.
- Then: does it read at normal speed, from where a player stands?

Then `python tools/clip_check.py <animal> <clip> --switches` (or `--duet <name>`), and for duets `python tools/duets.py --check`. Every flag is
mended or explained. `python tools/feel_report.py` gives the black sheet and the rhythm picture; its numbers never decide.

## Showing it

Players right in the chat (`SendUserFile`, `display: render`, an mp4 at 30 pictures a second, from the scratchpad): normal speed, then three times
slower. Real coats, the camera close and following. Two plain sentences, and what is still weak. Never a folder path.

## Into the game

- The work stays on its own branch until the user has seen it. An approved clip is locked: nobody reworks it unasked.
- It plays for a real reason the animal senses, never on a random roll.
- The animal's plan says what the code needs: when it starts, how it begins and ends, where each one stands, when the bite or the sound comes.
- Afterwards, add what this one taught to this guide in one line, and take out a line that proved wrong. It stays this short.

## The tools

On `master`: `clip_check.py`, `duets.py`, `motion_kit.py`, `feel_report.py`, `ref_fetch.py` and `ref_sheet.py` (real photos and video frames), `real_strides.py` (real timings and foot order). Still on the branches of 22 December, to be taken from there until they are merged:

| For | Tool | Branch |
|---|---|---|
| Two or more animals on one stage: weight, holds, feet, each part's timing | `tools/hunt_kit.py` | `claude/lioness-hunts-081210` |
| A body that hangs from its teeth, a head that looks in the world | `tools/spotted_hyena_hunt.py` | `claude/hyena-moves-22407a` |
| A long clip written as a score, every part on its own line | `tools/cheetah_score.py` | `claude/cheetah-moves-896778` |
| Films and sheets in the real coats | `tools/hunt_film.py` (several animals), `tools/coat_film.py`, `tools/clip_look.py` | hyena, cheetah, `claude/gemsbok-moves-7acd28` |

Three film tools do one job, and the pose kits overlap: each session built its own. They should become one film tool and one shared kit
before the next round of animations.
