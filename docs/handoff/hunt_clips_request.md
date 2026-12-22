# The hunting animations that do not exist yet (2026-12-22)

The user: "the issue i find with the hunting is there are missing animations". Checked the same day: every hunter's and prey's clip
file in the game against `neon/studio`. Everything Neon made is already in the game, so what is listed here has to be made.

**Taken by Claude (22 December 2026, the user's yes): parts 1 to 4, `docs/plans/hunt-animations.md`.** Neon: the lioness, impala, warthog,
gemsbok, cheetah and hyena are being animated in Claude's sessions until this line is gone. Part 5, the new models, is yours.

**Whole today:** lions on a buffalo (holds on both sides) and the cheetah on an impala (three duets). They are the measure for the rest.

## 1. Lions on other prey (they hunt only buffalo today)

| Pair | Missing |
|---|---|
| Lioness and grown gemsbok | the gemsbok's `held_sink` and `held_down`, its spots file, and the lioness's hold heights measured on it |
| Lioness and gemsbok calf | the same, small, as the buffalo calf has |
| Lioness and impala | a duet: the leap, the fall, the throat bite |
| Lioness and warthog | a duet; the grown boar may fight free with his tusks |

## 2. The hyena (it has no hunting move at all: only `bite`, `feed` and its paces)

- `run_bite`: a snap at a leg or flank at full run, without stopping.
- `cling_pull`: jaws closed on the prey, leaning back, tugging. A loop; two to four hyenas hold one animal.
- The prey's side for a gemsbok calf and an impala: held while standing, then down.
- `feed_tug`: two at one carcass pulling against each other. A duet.

## 3. The cheetah

- `eat`: it eats with the `drink` clip's lowered head today. Asked of Neon before.
- `pant`: lying after a sprint, sides heaving.

## 4. The prey's own moves

- Gemsbok: `mood_alert`, `snort_alarm`, a stumble when hit, `step_up_1000` and `step_down_1000`, a calf's play.
- Impala: the fawn's `hide`, flat in the grass (`rest` stands in today).

## 5. Whole new models, later

Cheetah cubs; a vulture's nest, egg and chick.

**Order:** 1 with the gemsbok first, then 2, then 3. Each pair is finished on both sides before the next one starts, so nothing hunts
in the game with half its moves. Each clip is checked offline once (`python tools/clip_check.py`), and the user sees it before it goes in.
