# Bosses Trait (NeoForge 1.21.1)

Not compiled or tested yet. Build it first.

## Get the .jar with GitHub (free)
1. Make a new repository on github.com.
2. "Add file > Upload files": drag in everything inside this folder, including `.github`.
   If `.github` does not upload, use "Add file > Create new file", name it
   `.github/workflows/build.yml` and paste the contents of that file.
3. Open the Actions tab, open the "Build mod" run, download `bossestrait-jar`.
4. Unzip it and put the .jar in your `mods` folder.

If the run fails, copy the red error text back into the chat.

## Or build on your PC
Install JDK 21 and Gradle 8.14, then run `gradle build`. The jar is in `build/libs`.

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
| iron_will | Armor bonus grows as health falls, +100 at 40% or lower |
| armor_break | Whoever the boss hits gets Sundered Armor I for 10 s |
| armor_corrode | Players hit by the boss lose armor durability 3x faster |

Edit `config/bossestrait/traits.json` to change numbers or make new traits, then `/bosstrait reload`.

Needs Pufferfish's Attributes, Apothic Attributes and Simply Swords for those traits.
The mod raises the armor limit from 30 to 1024 for every entity.
