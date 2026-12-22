# Termites 2.0 bug search, part 1: the bones

21 December 2026, by Claude with 13 agents, reading only. Nothing was changed. Covered: saving, the nest, the mound, walking, the galleries, life while you are far away, and who belongs to which colony. Part 2 is the life: food, young, alarms and scenes.

All of this is in the two Termites 2.0 test games. None of it is in the normal game.

The agents reported 41 finds. Many were the same bug seen by several of them. What is left is **23 bugs** and **6 choices for you**. Claude read the code of 1 to 7 again, line by line. Full details with the evidence: [termites-2-part-1.md](full/termites-2-part-1.md), under the names in brackets.

## The serious bugs

1. **The Cathedral stops growing at stage 4 of 13.** A builder sits in a tunnel, bites a window in the side and presses the first pellet outside. That pellet closes the window, and the game will not let anyone open it again for the second one. This really happened: in the long test both colonies tried the same blocks about 70 times each until the test ended. *(mound-1)*
2. **A Cathedral colony starves beside a full garden when you go away.** While you are far off, the game counts the garden as empty. The young die after 2 game days without food, the soldiers after 3 and the queen and king after about 5. *(nest-1)*
3. **Foragers caught outside when you leave drop dead when you come back.** They wait frozen with their grass, as designed, but their hunger clock runs on. After about 3 game days away they starve the second you return. *(away-1)*
4. **A young daughter queen can stop laying for good.** If you leave before her first five eggs are laid, save, and come back later, she thinks an egg may already have hatched and never lays again. *(save-story-1)*
5. **Winged adults starve at home while you are 80 blocks or more away and the nest is still loaded.** The nurses have become numbers, and the numbers skip anyone who still has a body. *(bodies-2)*
6. **Winged adults that grow up while you are away never appear.** The game looks for a place in a nursery room, and termite nests have none. They starve unseen. *(bodies-1)*
7. **One blocked garden bed stops all six gardens.** A torch or ladder over one bed is enough. In a big colony the nurses then come away with nothing from every bed. *(nest-2)*

## Smaller bugs

8. A raid can write one worker down as "closing the hole" and "fleeing" at once. If you save at that moment, the whole colony refuses to load. Phase 7.1 already has the repair. *(saving-1)*
9. A worker shut out with food searches for a way home every 2 seconds, with the most expensive search there is. This can make the game stutter. *(walking-2)*
10. Eggs and young can stay "not arrived yet" for ever if you load the game and walk off within a minute. They never hatch or grow, and they keep their place. *(save-story-3)*
11. A daughter colony's first young starve if you stay 80 to 190 blocks away for 2 game days. *(far-story-4)*
12. If a colony dies out while you are away, its queen and king stand frozen for ever. *(bodies-3)*
13. If we ever change hatching or feeding times, saved colonies that lost a king or got a new royal pair refuse to load. *(lineage-1)*

## Rare or small

14. A truly stuck forager with food is no longer rescued. Likely, not proven. *(away-3)*
15. A killed queen or king vanishes at once instead of falling over. *(bodies-4)*
16. A stung worker's load disappears instead of dropping. *(bodies-5)*
17. A hidden carrier is lost if its whole stretch of gallery is flooded. *(galleries-3)*
18. Half-dug blocks are remembered for ever, and very old nests could stop digging. Likely, not measured. *(nest-3)*
19. A termite whose arrival is refused by the game is lost but still counted. Phase 7.1 already has the repair. *(away-4)*
20. to 23. Only after the game crashes: a colony refused for a while, a new royal pair lost, an egg counted twice, a loaded worker there twice. *(saving-3, lineage-2, save-story-5, save-story-6)*

## Your call

These touch how the termites live, so they stay as they are until you decide, with Astra where it is their design.

- **A. Daughter colonies gather no food while you are away.** They live on what they have, and starve in the end. Astra switched this off on purpose, because an unseen worker cannot do the handoff at the garden. *(away-2)*
- **B. The Cathedral does not grow while you are away.** Also on purpose, as a safety for now. The old mound does grow. *(mound-3)*
- **C. Daughter colonies build the old mound, up to 32 blocks, not the 13-block Cathedral.** Nobody has written down which one they should build. *(mound-4)*
- **D. The one chance at a new royal pair runs out while you are away,** even with grown heirs waiting at home. *(lineage-3)*
- **E. A mound that cannot finish one block waits for ever.** That can happen with a player's stone in the way, or on a slope. The old mound went on to the next stage after a while. *(mound-2)*
- **F. A queen who vanishes without dying is never counted as lost.** Only other mods or commands could do this. *(lineage-4)*

## Not read yet

The wedding flight itself, and pairs that have just landed. That goes into part 2. A dead Cathedral wearing down, and Matabele moving into it, were not read either.
