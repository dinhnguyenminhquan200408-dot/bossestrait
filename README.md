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
| iron_will | +5 armor each time it is hurt, up to +50 |
| armor_break | Whoever the boss hits gets Sundered Armor I for 10 s |
| armor_corrode | Players hit by the boss lose armor durability 3x faster |
| piercing | Boss hits apply Armor Lower II for 15 s (EEEAB's Mobs) |
| one_hit_wonder | Under half health: 4x damage for 10 s, then Weakness for 30 s |
| speedy_boost | Speed III forever |
| totem | Once per boss: cancels death and heals to full |
| bleeding / wither / poison | 25% chance per hit, level I for 5 s |
| tremor_step | At 2/3 health: Tremor Step III for 1 min (Geomancy Plus) |

Edit `config/bossestrait/traits-v2.json` to change numbers or make new traits, then `/bosstrait reload`.

Needs Pufferfish's Attributes, Apothic Attributes and Simply Swords for those traits.
The mod raises the armor limit from 30 to 1024 for every entity.
