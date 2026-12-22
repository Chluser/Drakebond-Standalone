package ru.drakebond.worldgen;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import net.minecraft.world.level.ChunkPos;

public final class CrownPlacementCheck {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static long distanceSquared(ChunkPos a, ChunkPos b) {
        long x = a.x - b.x, z = a.z - b.z;
        return x*x + z*z;
    }

    public static void main(String[] args) throws Exception {
        int size, salt;
        String config = "/data/drakebond/worldgen/structure_set/black_crown.json";
        try (var file = new InputStreamReader(CrownPlacementCheck.class.getResourceAsStream(config), StandardCharsets.UTF_8)) {
            var placement = JsonParser.parseReader(file).getAsJsonObject().getAsJsonObject("placement");
            check("drakebond:black_crown".equals(placement.get("type").getAsString()), "custom placement");
            size = placement.get("spacing").getAsInt();
            salt = placement.get("salt").getAsInt();
        }
        check(size * 16 == 8000, "configured spacing");
        long closest = Long.MAX_VALUE;
        int checked = 0;
        var origins = new HashSet<ChunkPos>();
        // Touch all four forward neighbours including both diagonals. Cells farther
        // apart have at least one full intervening cell along one coordinate.
        int[][] neighbours = {{1,0}, {-1,1}, {0,1}, {1,1}};
        for (int i = 0; i < 64; i++) {
            long seed = switch (i) {
                case 0 -> 0;
                case 1 -> Long.MIN_VALUE;
                case 2 -> Long.MAX_VALUE;
                case 3 -> 2193118321L;
                default -> i * 314159265359L - 7111111111111L;
            };
            origins.add(CrownPlacement.Grid.candidate(seed, salt, size, 0, 0));
            for (int cellX = -32; cellX <= 32; cellX++) {
                for (int cellZ = -32; cellZ <= 32; cellZ++) {
                    int x = cellX * size, z = cellZ * size;
                    var a = CrownPlacement.Grid.candidate(seed, salt, size, x, z);
                    check(Math.floorDiv(a.x, size)==cellX && Math.floorDiv(a.z-1, size)==cellZ,
                            "entrance outside cell");
                    check(a.equals(CrownPlacement.Grid.candidate(seed, salt, size, x+size-1, z+size-1)),
                            "cell depends on query position");
                    check(a.equals(CrownPlacement.Grid.candidate(seed, salt, size, a.x, a.z)),
                            "candidate rejected by its own cell");
                    for (int[] diff : neighbours) {
                        var b = CrownPlacement.Grid.candidate(seed, salt, size, x+diff[0]*size, z+diff[1]*size);
                        closest = Math.min(closest, distanceSquared(a,b));
                        checked++;
                    }
                }
            }
        }
        check(origins.size()>50, "world seed should shift the grid");
        check(closest >= (long)size*size, "two entrances closer than 8000 blocks");
        System.out.println("PASS "+checked+" neighbouring Black Crown pairs across 64 seeds, minimum "+
                Math.sqrt(closest)*16+" blocks");
    }
}
