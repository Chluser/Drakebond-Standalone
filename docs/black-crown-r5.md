# Black Crown R5 — Treasures and defenders
Forge 1.20.1 / 47.4.20; Java 17. Start a newly generated world or explore a previously ungenerated structure. R4 chunks keep their original blocks and empty chests.

Use `/locate structure drakebond:black_crown`. In the QA world (seed `2193118321`), use `/tp @s -760 64 470` to arrive at the lower stairs.

Eight vanilla chests: two hall caches, four ossuary caches, two arena vaults. Contents roll on first opening from per-position, world-seeded tables. Nothing is refilled after opening. Chests in the arena also roll one enchanted gear or enchanted book entry. Odds of an enchanted golden apple are respectively 4%, 9%, 22% per chest. At zero loot luck the supplied 1.20.1 Ancient City main chest table is about 8.38%; the hall is more generous with supplies rather than jackpot odds. Compare: `python3 tools/build_black_crown_loot.py --check --vanilla /path/to/1.20.1.jar`.

Four normal spawners, two zombies and two skeletons. They are placed away from the threshold in opposite corners of the covered hall and in two covered side niches of the ossuary. No spawners in the open arena, eggs, altered dragon behavior or bosses. Light the dark floor around a cage, or break the cage with a pickaxe.

Structure placement, terrain-graded stairs, ring, and existing dragon systems are identical to R4. Only the four baffle-roofed spawner alcoves and their local lighting modify the layout.
