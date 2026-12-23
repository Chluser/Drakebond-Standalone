# A wingbeat and two trails of sparks for the arriving player only.
execute if dimension drakebond:dragon_realm rotated ~ 0 run playsound minecraft:entity.ender_dragon.flap ambient @s ^ ^4 ^3 0.75 0.72
execute if dimension drakebond:dragon_realm rotated ~ 0 run particle minecraft:reverse_portal ^1.8 ^2.2 ^3 0.45 0.55 0.35 0.15 22 normal @s
execute if dimension drakebond:dragon_realm rotated ~ 0 run particle minecraft:reverse_portal ^-1.8 ^2.2 ^3 0.45 0.55 0.35 0.15 22 normal @s
execute if dimension drakebond:dragon_realm rotated ~ 0 run particle minecraft:end_rod ^ ^3 ^4 1.55 0.35 0.3 0.025 12 normal @s
