0.41.0
Genes, breeds, sexes and a lot more for mod and datapack authors.

This release gathers everything since 0.29.3.

**Individuals**
- Genes per animal: a species can declare which traits vary and by how much (`stats` block). Each animal is born with its own values, saves them and passes them to its young. `Individuals.factor` applies them.
- Breeds: any datapack can add breeds to a species, with biome, traits and appearance genes. Each animal stores its breeds as percentages.
- Sexes: a species can declare how males and females differ (`sexes` block).
- Young inherit their parents' personality, with some variation. An animal that transforms keeps its personality.
- New `individuals` config: differences on or off, their strength, going beyond what's natural, breeds, sexes and whether breeding needs a male and a female.
- `/quickening inspect` shows genes, breeds and sex.

**Turning vanilla off**
- A species can switch off what Minecraft does outside its AI (`vanilla_off`): random eating, rearing on hits, picking up items, ambient sounds, always or only during some actions. Other mods can register their own switches (`VanillaSwitches`).
- Memories that Minecraft gives a mob after a hit expire again.

**Senses and decisions**
- Sight takes into account how visible each thing is: light, night vision, sneaking, moving, invisibility and mob heads.
- Blood scent: anything hurt leaves blood for a few seconds.
- Grudges: a mob remembers whoever provoked it and can tell others of its kind.
- Guarding an area or someone it follows.
- Many new decision inputs (difficulty, moon phase, light level, dimension, sun exposure, being looked at, target visibility and more).

**Movement and combat**
- New movement modes: hopping, gliding, ghast-style floating and teleporting (including a "blink" when the target is far or unreachable). Other mods can register their own.
- Combat behaviours for monster mods: melee (with leaps and hit-and-run), ranged with distance keeping, charged abilities, stalking, ambushes, searching for a lost target and seeking shade.
- Mobs can hand control back to their vanilla AI for a single action.
- Opt-in needs: a need can rise only in species that list it. New block collection need.
- New `young_climb` value in `locomotion`.

**Config**
- Per-mob switches for monsters, with a list for mobs from other mods: turn one off and it goes back to vanilla AI, even while playing.
- Config screen in the Mods menu.

**Fixes and performance**
- Mobs using vanilla navigation no longer recompute their path every time they think.
- Animations cost a bit less.
- Fixed a rare crash while loading species files.
- New icon.
