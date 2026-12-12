0.35.0
Fixes after playtesting 0.33.0.

- Mouths: only the camel keeps its opening jaw. On every other animal the open mouth looked odd, so it is gone; they chew and ruminate with a slight nod of the head and the bite timing stays the same.
- Fear is saved with the animal: who hit it and how long it stays scared, nervous and wary. Leaving and rejoining the world or unloading the chunk no longer makes it forget, and while the game is frozen (/tick freeze) the timers don't run.
- Footing of big animals (cows, mooshrooms, horses, donkeys, mules, llamas and camels): an animal standing still on just the corner of a block steps down instead of hanging in the air, and one with its hind (or front) legs over empty space shuffles forward (or back) until its legs have ground under them. The body tilts at most 18° to follow the ground. Option `body.support_fix` (on by default).

Requires Quickening API 0.35.0 and GeckoLib 5.5.7 or newer.
