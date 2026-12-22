# The royal pair

Termites 2.0 • 12 December 2026 • Royal pair direction approved • Mature king interactions proposed below

**The first scene ends when a worker takes over care of the brood.** Follow the same two founders from the moment they close the entrance to the moment a nurse feeds them. Keep the camera inside the chamber so the change in responsibility is visible.

## What the player sees

1. **Closing the chamber.** Start with two similarly sized, mobile adults. They dig together. The king backs into the chamber and packs the last gap from inside. He turns toward the queen when the passage closes. Keep a clear patch of floor beside her for the eggs.
2. **The first clutch.** The queen pauses to lay each of five eggs. Give the king a small job the player can recognize. He approaches an egg left at the edge, touches it with his antennae and moves it into the cluster. Try this with one egg first. If the cluster is already together, he leaves it alone.
3. **The first worker.** Let the king continue tending the cluster while the first worker opens the exit. When a minor starts caring for the brood, the king yields that space. If a major emerges first, the king can keep attending until a nurse takes over. Count each feeding once, even if two adults reach the same larva.
4. **The first meal from the garden.** Follow a nurse from a ripe comb to the queen's head. The king waits nearby for his own meal. Preserve the existing grace period before the colony establishes its first comb. Check that the first feeding actually changes the recipient's hunger.
5. **A mature chamber.** Keep the king mobile. As the queen's abdomen expands, leave access to her head for nurses and to the other end for workers collecting eggs. As the abdomen grows, widen the visible gaps between its segments and gradually shorten her stride. Keep the increase in laying rate. Workers maintain clearance, groom her and collect eggs while major soldiers guard the entrances. Once she stops walking, use antenna sweeps, mouth contact and subtle movement between abdominal segments to show that she is alive.

## Existing behavior to preserve and measure

The [king](../../../savanna/src/main/java/com/antcolonies/savanna/entity/TermiteKingEntity.java) already helps dig and closes the entrance. The [queen](../../../savanna/src/main/java/com/antcolonies/savanna/entity/TermiteQueenEntity.java) starts near his size. The [profile](../../../savanna/src/main/resources/data/antcolonies/species/macrotermes.json) sets her full growth target at 60 members, limits growth to a quarter of the range per game day and stops walking at half growth. Keep these values for the baseline. Compare the same chamber at founding, half growth and full growth. Check whether the increased soldier population changes when she reaches those stages before adjusting timing.

## First tests

- Save while the king is moving an egg. Reload and count five founding eggs or their surviving descendants, with no extra laying triggered by moving the egg.
- Repeat with the first worker occupied outside. Observe who tends the brood, then watch the handoff when a nurse arrives.
- Repeat the [two-egg recovery](Species-and-castes.md#the-two-egg-recovery) under its existing conditions. A failed recovery must not start a third clutch.
- At the mature target of 200 workers and 50 soldiers, watch two nurses, an egg carrier and the king pass the queen. Check that guards leave both approaches accessible and that hungry soldiers do not prevent royal feeding.

**First prototype proposal** — Make the king's egg gathering and the handoff to a nurse visible with existing models. See [when a royal dies](Royal-succession.md) for succession rules.

## The king after the first workers arrive

**Approved direction** — Give the king a continuing role beside the queen after nurses take over. Keep the same individual recognizable from the sealed chamber to the mature mound.

A [field study of M. bellicosus](https://pmc.ncbi.nlm.nih.gov/articles/PMC6003524/) documents long-lived kings and queens. A [study of two Reticulitermes species](https://pmc.ncbi.nlm.nih.gov/articles/PMC6342128/) recorded grooming and antenna contact during founding. The second study concerns different species and an earlier life stage. The following mature interactions are game proposals.

### First scene to try — the returning nurse

A minor worker approaches the queen with food. The king is beside her head. He draws his antennae back and steps to the open side of her shoulder. The nurse feeds the queen and leaves. He approaches again, briefly touches antennae with her and settles beside her. Later a nurse brings his own meal. He holds still until the transfer finishes.

Trigger the step aside only when he occupies the approach of a nurse with a delivery. If both sides are crowded, let the nurse try another approach and keep the egg collection route clear. Give a feeding already in progress priority. Wait for the last nurse to pass before returning.

### Other moments to try separately

- **Quiet chamber.** Between visits, the king briefly grooms the base of one of the queen's antennae. Keep long periods of rest and his existing self-grooming.
- **A missed egg.** Reuse his founding behavior when an egg lies outside the collection area and no worker is collecting it. He brings it within reach of a nurse. Test only after egg ownership survives interruptions.
- **A local disturbance.** If an alarm reaches the chamber, he moves to the sheltered side of the queen, leaving the doorway clear for soldiers. A distant skirmish alone should leave him undisturbed.

### How to judge the first scene

Compare the same mature chamber with the king beside the queen's head and with him already out of the way. Watch one nurse, then two arriving together. Record successful meals, blocked time and whether the king returns too soon. Reload mid-approach and verify that each meal is consumed once. Keep the behavior if it improves access in the crowded case and leaves the clear case alone. Keep fertility, lifespan and food production independent of social animations.
