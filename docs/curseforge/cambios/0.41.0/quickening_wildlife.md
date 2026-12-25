0.41.0
Every animal is different, and the cow is the first one finished.

This release gathers everything since 0.29.3.

**Individuals and breeds**
- Every animal is different. Some run faster, last longer, have more health or hit harder than others of their kind, and their young take after them. Breeding the best with the best can go beyond what's natural, up to a limit. It can be turned off or tuned in the Quickening API config (`individuals`).
- Moving burns energy: the faster an animal goes, the hungrier it gets.
- Cow breeds: Angus, Hereford, Holstein, Jersey and Charolais. Each part of the world has its own, by biome, and each differs in milk, health and size. Calves are half of each parent.
- Bulls and cows. Bulls are bigger, tougher and braver. Breeding takes a bull and a cow.
- Milk isn't endless: after milking, a cow needs about half a day to refill, depending on breed and genes. Bulls give none. `cows.infinite_milk` brings back vanilla milk.
- Beef depends on the cow's size. Leather is unchanged.
- Animals already in your world keep their differences, and old cows get a breed and a sex.

**The new cow**
- Cows and mooshrooms are rebuilt from scratch: real proportions, their own neck, eyes on the sides and a jaw that chews. Each one has its own markings and horns for life. Colour, pattern and horns come from its genes.
- Bulls look different: heavier chest and neck, a hump and no udder.
- Calves grow up gradually with the markings they'll have as adults. They're clumsy: they stop and measure a jump before climbing a block, sometimes fall short and try again.
- Mooshrooms carry 3D mushrooms, different on each one.
- New animations: walk, trot, gallop, graze, drink, ruminate, lie down, sleep with the head on the flank, wake up and stand up.
- Five-segment tail with physics that collides with the legs, the rump and the ground, and lashes at flies.
- Hooves follow the ground on slopes, slabs and stairs; the torso tilts and the legs stay straight.
- The hitbox sits on the front legs and the rump follows like a trailer, so the body no longer clips through walls when turning. The rump has its own hitbox for hitting, milking and feeding. Players can't walk through cows.

**Provisional models**
- Sheep, pigs, goats, horses, donkeys, mules, llamas, trader llamas and camels have provisional GeckoLib models with gaze, blinking, stepped turns, two-piece legs, mouths where they fit and tails with physics. They will be redone like the cow.
- Horses: coats, markings, saddle, dyed armour and a mane with inertia. Donkeys and mules: saddle and chests. Llamas: carpets, trader llama decor and chests. Camels: saddle and sitting.
- Flinch when hit and shake off water now play on every animated animal.

**Behaviour**
- A hit sends an animal running at once, far away (15 to 30+ blocks). It stays nervous for a while, remembers who hit it and runs again if they come close. The herd catches the fright. Fright is saved with the animal.
- Fleeing is much faster: you can't catch a fleeing horse on foot. Babies run a bit slower.
- A scare gets a lying animal up in one jump. Eating, sitting or sleeping animals no longer freeze when hit.
- Llamas warn before they spit: ears back, then nose up with a snort. Push further and they spit once. Against a wolf or a fox they guard the herd. Babies don't spit.
- Backing away while facing a threat is now rare: a mother with her baby, a cornered animal, or one with defences facing something small.
- Animals no longer do what vanilla Minecraft made them do outside their AI: random eating, rearing, picking up items, foxes waking up in storms, armadillos rolling up on every hit, cats standing up while stalking, and sounds while sleeping or hiding.
- Fixes: axolotls no longer play dead forever after a hit, pufferfish puff up every time, goats can lose a horn on hard blocks again.
- Animals almost one block wide fit through one-block gaps.

**Other**
- Riding is off by default (horses, donkeys, mules, llamas, camels, pigs, striders and nautiluses). Turn it on with `riding.no_riding`.
- Config screen in the Mods menu.
- The husk and the allay are no longer part of Wildlife and use their vanilla AI.
- New icon.

Requires Quickening API 0.41.0 and GeckoLib 5.5.7 or newer.
