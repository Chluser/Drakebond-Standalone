package ru.drakebond.worldgen;

import ru.drakebond.Drakebond;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Registry IDs are shared with the bundled worldgen definitions. */
public final class CrownWorldgen {
    private static final String ID = "black_crown";
    private static final DeferredRegister<StructurePlacementType<?>> PLACEMENTS =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, Drakebond.ID);
    static final RegistryObject<StructurePlacementType<CrownPlacement>> PLACEMENT =
            PLACEMENTS.register(ID, () -> () -> CrownPlacement.CODEC);
    private static final DeferredRegister<StructureType<?>> STRUCTURES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, Drakebond.ID);
    private static final DeferredRegister<StructurePieceType> PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, Drakebond.ID);
    static final RegistryObject<StructureType<BlackCrownStructure>> CROWN =
            STRUCTURES.register(ID, () -> () -> BlackCrownStructure.CODEC);
    static final RegistryObject<StructurePieceType> CROWN_PIECE =
            PIECES.register(ID, () -> BlackCrownPiece::new);
    static final RegistryObject<StructurePieceType> CROWN_APPROACH =
            PIECES.register("black_crown_approach", () -> BlackCrownApproachPiece::new);

    private CrownWorldgen() {}

    public static void register(IEventBus bus) {
        PLACEMENTS.register(bus);
        STRUCTURES.register(bus);
        PIECES.register(bus);
    }
}
