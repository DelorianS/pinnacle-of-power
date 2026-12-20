# Campaign progression and research

## Design decisions

**Let the next line acknowledge what just happened.** In a text adventure experiment, Fendt and colleagues found that explicit feedback about choices often preserved reported agency even in a linear version of the story. The result was specific to their game. In Twin Suns the branches remain consequential. The next conversation responds to the actual deed, from Jori’s receipt after a first fee to Mara’s message after the fleet victory. At Moraband the oath changes both the next voice and the playable objective. See [Fendt et al., *Achieving the Illusion of Agency* (2012)](https://ciigar.csc.ncsu.edu/files/bib/Fendt2012-IllusionOfAgency.pdf).

**Show the instruction when it matters.** Andersen and colleagues compared tutorials across three games. Contextual instruction helped most in the complex game, Foldit, where players completed 40% more levels with contextual guidance than with the manual. The advantage did not generalize to the simpler games. Here, a freight job changes its instructions at packing, inspection and handover. The story guide yields to the Ilum training display and the timed battle. Players can hide it and look up the next step in the book. See [Andersen et al., *The Impact of Tutorials on Games of Varying Complexity* (CHI 2012), Table 3](https://centerforgamescience.org/files/projects/game-abtesting/chi2012/chi2012.pdf).

**Keep player choice and visible mastery together.** Ryan, Rigby and Przybylski found associations between perceived autonomy, competence and enjoyment in their game studies. Players here can earn levels through several play styles. The XP meter shows exactly how much progress carries forward. A player can put a tomb visit aside, keep their oath and resume a career without losing progress. See [Ryan, Rigby and Przybylski, *The Motivational Pull of Video Games* (2006)](https://selfdeterminationtheory.org/SDT/documents/2006_RyanRigbyPrzybylski_MandE.pdf).

**Keep the challenge optional.** In [Klarkowski et al., *Operationalising and Evaluating Sub-Optimal and Optimal Play Experiences through Challenge-Skill Manipulation* (CHI 2016), p. 5591](https://www.cs.mcgill.ca/~jeromew/data/COMP766/CHI2016/p5583-klarkowski.pdf#page=9), players reported more interest and enjoyment in the balanced condition than in either the boredom or overload condition. Their players were relatively experienced. Here an experienced pilot can time a transmission, a crew can split up to link relays, and players at shrines can choose a precision shortcut. Ignoring the extra challenge preserves the ordinary route. These choices need playtesting with new players too.

## Where repetition crept in

| Friction | Change | What to watch in playtests |
| --- | --- | --- |
| Five seconds of waiting at customs | One signal window with visual and audio cues, lower risk and a delivery bonus | Does the first prompt make sense during landing? Compare remapped keys and high latency. |
| Crouching for identical timers at two shrines | Track a wisp on Dathomir or let go on the chime on Moraband. A perfect rite changes the conversation. | Can players who play without sound complete both versions? |
| Defending a pad long after eight kills | Risk leaving cover to link three relays, or hold the line until time runs out | Compare solo attempts and coordinated crews. Can both follow the next direction? |
| Skill points with no career purchase | Permanent blaster or job training, plus new ways to earn an extra half payout in XP | Do first-time hunters and runners find training after their first job? |
| Small fixed payouts late in the game | Give full missions a minimum payout based on the current level requirement | Count repeated missions and compare the time spent on different routes. |

## Relic collection

In three experiments reported in [*Achievement unlocked!*](https://www.sciencedirect.com/science/article/pii/S074756321930086X), achievements increased persistence without a corresponding improvement in self-reported interest or enjoyment. That distinction informed the [boss spoils](RELICS.md) design. A serial and a first-find mark document the achievement. The reward also gives the player a new tactical decision, such as crossing Bane’s four-block threshold or bouncing a shot off cover. In playtests, watch what players do with the item after claiming it and how quickly they understand the ability. The drop rates and abilities are tuning choices for this mod.

## Tuning and playtest targets

The [8% growth rate, XP awards and level 50 cap](CHRONICLE.md#galactic-levels) are initial balance choices. None of the studies tested this curve. Each path has an early milestone that reaches level 2 without requiring combat farming. Without optional bonuses, a new smuggler choosing a career and handing in one shipment has 130 XP, or level 2 with 30 XP remaining toward level 3. A new witch gets 125 XP for choosing the coven and completing the three threads. A first-time Jedi reaches level 2 by forging a blade. Quest claims and enemy defeats can bring these milestones forward.

At level 49 the cost of the next level is 4,021 XP. At a fixed 95 XP per delivery it took 43 runs from an empty bar. The new minimum of 8% rounded up gives 322 XP. That takes 13 ordinary deliveries or 9 matched deliveries at 483 XP each, assuming no other XP. The mission bonus is calculated after the minimum and rounded down. Enemy farming still gives the same fixed awards.

For a balance pass, compare time to first level, time between later levels and how often players need to reopen the book to find a destination. Test a new character and an existing save, including a detour to Bane and a return from a failed contract. Separate playtesting of pacing from the automated checks of rewards and story state. A passing test suite cannot establish that the pacing feels right.
