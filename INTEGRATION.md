# Drakebond 2.1.0

Use Forge 47.4.20 on Minecraft 1.20.1 with Java 17. Put one standalone Drakebond JAR in the profile. Use the same version on both sides of a multiplayer connection.

## Save compatibility

- Drakebond 2.x keeps the `drakebond:end_drake` entity ID and stores the original skills, talents, cargo and staff links. Alpha 1 harness, clutch and growth fields are read during migration. The old astral egg remains available to existing saves and recipes.
- New eggs use the breed registry and the incubation and growth settings of the corresponding breed. Test changes on a copy of the world. The separate 1.x add-on and Dragon Mounts: Legacy are incompatible with this standalone profile.
- Mothers saved with 164 maximum health load with the same fraction of 360 HP. The arena anchor is sent to clients when the Mother spawns. Music follows each participant inside the arena.
- A staff bound before 2.0.9 still finds the same dragon. Right-click that dragon with the staff to refresh an outdated breed label. A successful cross-dimensional recall also refreshes the label.

## Building and checking

Run `./gradlew clean build` on JDK 17. Verify the reobfuscated JAR with `python3 src/test/verify-package.py build/libs/drakebond-2.1.0.jar`. See [QA.txt](QA.txt) for the scope of earlier checks.

## Sources

The standalone edition integrates the relocated Dragon Mounts: Legacy engine and renderer. The original shared atlas set contains 24 breed layers and a dissolution mask. The Mother uses two additional layers. See [the geometry notes](tools/dragon_art/SHARED-MODEL.md), [the music sources](tools/crown_music/README.md) and [the integration credits](src/main/resources/THIRD-PARTY-NOTICES.txt).
