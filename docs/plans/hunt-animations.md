# The hunting animations: how they are made

22 December 2026. The user: "take your time 0 rush were making art be patient and think like a creative than just a pure coder", and
"work fully autonomously I will look over the finished product". The list of what is missing: `docs/handoff/hunt_clips_request.md`.

## Four sessions, one animal each

Only the owner changes an animal's files, so two sessions never write the same clip file.

| Session | Owns | Makes, in this order |
|---|---|---|
| Lioness | lioness, impala, warthog | she catches an impala; a warthog; then the gemsbok, once its set-up is done |
| Hyena | spotted hyena | the running bite; two tugging at one carcass; the grab and pull; then the gemsbok calf's side, after its set-up |
| Cheetah | cheetah | eating at a carcass; panting after a sprint |
| Gemsbok | gemsbok | its set-up in the engine first (body plan, clip maker; its looks do not change); then alarm, snort, stumble, steps, a calf's play |

The hyena's and the cheetah's makers (`tools/*_models.py`, `tools/*_anims.py`) are only on `neon/studio`: take those files one by one
(`git checkout neon/studio -- <file>`), never merge that branch, and check that they still make the game's own files before use.

## The path of one animation

1. **The story, in words.** One sentence of what the watcher should feel, then the moments, each with its reason: who decides what,
   when it nearly goes wrong, when it is over. Then the timing, from footage of the real animal at normal speed (muted before it plays).
   Footage is looked at, never downloaded.
2. **Three rival versions.** Three agents, each alone, each given a different way in: the hunter's story, the prey's story, the weight and
   the ground. Each delivers its own five or six key poses as pictures, and why.
3. **One choice.** The session picks one, or joins the best parts, and writes down why. The poses must read in plain black shapes.
4. **One maker.** The session itself animates the whole, so it moves as one piece: big shapes first, then weight, then the small things (an
   ear, a tail, dust from a hoof, a breath). Real body language, never cartoon.
5. **The same three as critics,** each seeing only pictures:
   - one gets the black sheet (`feel_report.py --black`) and nothing else, not even the animal's name, and says what happens;
   - one compares weight and timing with the footage and the rhythm picture;
   - one looks for anything stiff, fake or dead.
6. **Again, until a critic's complaint is taste and not a fault.** The same fault still there after two tries: stop, say what the idea
   assumed, start from a new idea. No try is wasted by throwing it away.
7. **The engine's checks** (`clip_check.py`, `--duet`, `--switches`, `duets.py --check`): every flag fixed or explained.
8. **The video** (`clip_check.py ... --video`), at normal speed and slowed, for the user.

At most three agents at once in a session.

## What makes it alive (look for these)

- Weight: a falling body is fastest just before it lands; legs give way one after another, never all at once.
- The two are joined: when the prey jerks, the hunter's shoulders and neck are pulled with it.
- Uneven time: struggles come in bursts with pauses. Even spacing looks like a clock (the eagle's hare kicks every half second: do better).
- One part leads, the others follow: the head turns, then the chest, then the hips, the tail last.
- Left and right never do the same thing at the same moment.
- Stillness is a choice: a held throat bite is nearly still, but she breathes, shifts a paw, watches.
- No blood or gore beyond what the game already shows.

`python tools/feel_report.py` gives the sheets, the rhythm picture and two numbers. Its numbers compare versions of one clip; they never
decide. A clip can score well and be dull.

## Done means

- The clips, their makers, plans and tables are on the session's own branch, committed often and pushed. **Not merged, and no Java that
  plays them:** nothing new goes into the user's game before they have seen it.
- A video of each, and one sheet of its key poses, sent to the user with two plain sentences.
- What is still weak is said plainly.
