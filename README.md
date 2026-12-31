# Bosses Trait (NeoForge 1.21.1)

Builds on GitHub; not yet tested in game.

## Download
Open **Releases** on the repository page and download the `.jar`, then put it in your `mods` folder.

## In game (needs cheats / op)
    /bosstrait add <mob id> <trait>
    /bosstrait remove <mob id> <trait>
    /bosstrait clear <mob id>
    /bosstrait list
    /bosstrait traits
    /bosstrait reload

Example: `/bosstrait add minecraft:wither iron_body`

## Traits
| Trait | What it does |
|---|---|
| iron_body | +30% puffish ranged_damage and +30% puffish melee_resistance |
| anti_heal | Whoever the boss hits gets Grievous V for 1 min |
| regeneration | Regen II always; Regen IV for 1 min when it drops below half health |
| iron_will | +5 armor each time it is hurt, up to +50; drains after 30 s without damage |
| armor_break | Boss hits apply Armor Lower II for 15 s (EEEAB's Mobs) |
| armor_corrode | Players hit by the boss lose armor durability 3x faster |
| one_hit_wonder | Under half health: 4x damage for 10 s, then Weakness for 30 s |
| speedy_boost | Speed III forever |
| totem | Once per boss: cancels death and heals to full |
| bleeding / wither / poison | 25% chance per hit, level III for 5 s |
| disarm | 30% chance per attack to drop a player's shield, otherwise the main hand item |
| super_saiyan | Under 40% health: Slowness IV for 15 s, then full heal, +50% max health, +30% damage, Resistance IV |
| guard | 25% chance to block a hit over 20 hearts or over 10% of max health |
| aura_monster | Has Crushing Presence while under 60% health |
| solar_burn | Every 20-40 s the boss gains Solar Storm II for 30 s |
| living_bomb | Every 20-40 s, players within 30 blocks get Living Bomb for 5 s |
| no_magic | Every 20-40 s, players within 30 blocks get Blackout for 1 min |
| aerial_collapse | Every 20-40 s, players within 12 blocks get Aerial Collapse for 5 s |
| no_fly_zone | Players within 30 blocks have Sunbird Curse (Alex's Mobs) |
| armoring | +30% armor |
| shield | Takes 40% less arrow damage |
| plated | Takes 40% less arrow damage |
| vampire | Heals 30% of the damage it deals |
| thorns_skin | Reflects 15% of melee damage |
| adaptive | 10% less per repeated damage type, up to 50% |
| summoner | Calls 3 vexes at 70% and 30% health |
| grappler | Every 15 s pulls the farthest player in |
| shockwave | 5 hits within 3 s knock players back |
| mana_eater | Hits drain 30 Iron's Spells mana and heal the boss 2% |
| last_stand | At 10% health, immune for 5 s, then takes 50% more damage |
| frenzy | Each hit gives +5% speed and damage (max 10), reset after 8 s without a hit |
| executioner | 50% more damage to players under 30% health |
| anti_ranged | 4% less damage per block beyond 5, up to 60% |
| sleeping_giant | +10% damage per minute of fighting, up to +100% |
| blink | 25% chance after a hit to teleport behind the attacker |
| meteor | Every 12 s marks a player, explodes there 2 s later |
| cleanser | Removes harmful effects every 20 s (except Slowness and Weakness) |
| thief | Each hit steals one good effect |
| pack_leader | Hostile mobs within 12 blocks get Speed II and Strength I |
| blood_moon | At night: 50% more damage, takes 25% less |
| slow_hit | Boss hits apply Overly Heavy Weapon for 5 s |
| echoing_strikes | Boss always has Echoing Strikes IV |

Edit `config/bossestrait/traits-v3.json` to change numbers or make new traits, then `/bosstrait reload`.

Needs Pufferfish's Attributes, Apothic Attributes and EEEAB's Mobs for those traits.
The mod raises the armor limit from 30 to 1024 for every entity.


## Moving to another world or PC
Which boss has which trait is in `config/bossestrait/bosses.json`, shared by every world in that game folder.
For another PC, server or modpack, copy the whole `config/bossestrait` folder.
