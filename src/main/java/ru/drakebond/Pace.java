package ru.drakebond;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

final class Pace {
    private static final ForgeConfigSpec.Builder B=new ForgeConfigSpec.Builder();
    private static final ForgeConfigSpec.IntValue HATCH=B.comment("Loaded seconds to hatch, 0 for random tick incubation.").defineInRange("hatchSeconds",60,0,86400);
    private static final ForgeConfigSpec.IntValue GROW=B.comment("Loaded seconds until adult. Use 3600 for regular growth.").defineInRange("growthSeconds",60,2,86400);
    static final ForgeConfigSpec SPEC=B.build();
    static int hatch(){return HATCH.get()*20;}
    static int growth(){return GROW.get()*20;}
}
