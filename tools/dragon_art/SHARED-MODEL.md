# Shared Drakebond geometry • 8 breeds

Base: approved Fire pilot source, SHA-256 `621d839d18a25be53bcdcfb3ab6efe1441dec9abc55c3f52ec56e341481d5b7b`. This is a private source edition, not a binary or a publication. The accepted Fire-only model was first shown in the five-view study. Its ancestry and licence are unchanged.

## Runtime
The renderer bakes exactly one model layer: `DragonModel.createSharedBodyLayer()`. Its skull and paws use the identical compiled geometry definition designed for Fire. All eight use paired tail ridges, normal-width legs, the same four-section horns, cheek scutes, toe pads and three separate claws per foot. There is no model selection by breed; the old geometry-property resource listener and three obsolete alternate-shape properties have been retired. Breed texture lookup and material passes still run separately, including the Ghost wing depth mask, Ice translucency, saddle overlay and death dissolve. External packs that targeted the old per-breed geometry switches should not expect them to change this shared mesh.

## Art
Fire body, glow and saddle are identical to the accepted Fire-only ZIP, byte for byte. All 7 other body atlases have custom markings on the new model islands and no artificial painted claw across the foot. The new small emissive growth band is used for Ghost, End, Ice and Nether; Aether, Forest and Water keep their luminous accents elsewhere. The existing saddle correctly wraps the unchanged torso; all eight saddle files remain byte-identical. The common dissolve no longer generates pixels used only by abandoned Water tail-horn islands; no pixel sampled by the approved Fire geometry changed. The code keeps the same animation, controls, gameplay, breeds, saves, world data, combat rules and attribution.

## Verification
* `python3 tools/dragon_art/paint_atlas.py` reproduces the original breed art and the shared dissolve FROM SCRATCH.
* `python3 tools/dragon_art/verify_art.py --rebuild --base-zip /path/to/Drakebond-2.0.0-alpha.2-Fire-Geometry-Source.zip` checks material hashes, Fire preservation, shared dissolve over Fire UV, upstream behaviour and attribution, visibility of membrane texels, and full reconstruction.
* `python3 tools/dragon_art/test_fire_pilot.py` checks the single baked model, 8 distinct fit-to-geometry palette sets, no UV conflicts, texture coverage, saddle leakage, 100 oriented-box attachment checks and 464 clearance checks across representative standing and gliding poses. These are geometry checks, not a proof over all possible ticks.
* `python3 tools/dragon_art/shared_model_sheet.py turntable.png` reproduces the clearly labelled comparative model renders.
* Actual client QA, when available, is reported separately from the geometry tests. Death and third-party shaders are not asserted by the mesh tests.
