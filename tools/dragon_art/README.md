# Current shared-model edition
See [SHARED-MODEL.md](SHARED-MODEL.md) for the four-panel UV layout, per-breed death masks, reconstruction commands and offline viewer. The following notes describe historical releases. The old source ZIP comparison and its command line belong to those releases.

# Historical update · Fire geometry
The approved Fire pilot is documented in [FIRE-PILOT.md](FIRE-PILOT.md). For the current compare command, pass the previous Original-Breed-Atlases-source.zip to verify_art.py --base-zip, not the older Ghost-only ZIP. The prior edition design notes below are preserved for provenance.

# Original dragon art, December 2026

This source edition starts from the accepted Ghost-wing depth patch (source ZIP SHA-256 240832d431b869327617ab4e2ba613fea515aa6a6f89f1758507c2a0b8cc341b). Rebuild these original PNGs with Python 3 and Pillow:

    python3 tools/dragon_art/paint_atlas.py --layout /path/to/uv-layout.json
    python3 tools/dragon_art/verify_art.py --rebuild --base-zip /path/to/original-Ghost-wing-fix-source.zip

All three 256×256 PNG layers (RGBA8) are reconstructed for each breed. The generator starts with empty canvases. uv_layout.py transcribes and asserts the exact relevant calls in DragonModel.java; regular cubes use Mojang's six-face unwrap; zero-height wing cubes each use distinct upper/lower planar UVs. Wing outlines are original geometry-based curve formulas, not an extracted mask or a traced silhouette. Both sides sample the same atlas with the native mirrored winding. The branch variants are Fire paired tail ridges, Ghost thin legs, Water tail horns (other five use standard properties). None of these original Java/JSON files changed. The negative -1 texel in the short finger rectangle is deliberately unpainted at either wrap/clamp edge. Body and saddle use cutout. The saddle uses a physical wraparound overlay drawn against body UVs, not additional geometry. Normal glow retains exactly the existing runtime pass; Ghost's nearly opaque painted areas are A=250..253 and remain compatible with the inherited depth prepass, and empty pixels remain A=0. Ice's separate pale wing glow stays translucent (A=169..190). All other membranes are cutout base textures.

| Breed | Material design |
| --- | --- |
| Ghost | Cold slate scale plates, curled blue-grey glyph membranes and an amethyst-and-steel harness. |
| Fire | Graphite plates separated by ember seams, hot glass membranes and orange horn tips. |
| Aether | Air-blue layered porcelain and gold edges, segmented cloud plumes. |
| End | Obsidian-purple constellations, ringed void marks and crystalline horns. |
| Forest | Mossy vertical bark faces with leaf-rib membranes and rawhide tack. |
| Ice | Angled crystal fracture planes and translucent pale turquoise facets. |
| Nether | Red-black obsidian ridges with ruby eyes and bone-tipped slag striations. |
| Water | Teal fish scales, tidal ripples, pale horn tips and tail crest accents. |

dissolve.png is a new procedural fracture map for the existing death layer. Its geometry mask preserves true silhouette gaps. Death Java/render timing is unchanged. The old Alpha 1 textures/entity/{nocturne,starlight}.png are not fetched by the active renderer, whose only four texture stems are body, glow, saddle, and dissolve; those inactive legacy files were not moved or modified. Egg and block art, UI, sound and behavior are outside this repaint. Third-party notices and license history remain bundled. This original source art distribution is GPL-3.0-only.

Concept moodboard: original text prompt made with built-in ImageGen, only as a Ghost/Fire visual idea (slate/blue spirals and ember graphite). No generated pixels or outsourced overlays are embedded or projected into any texture. Authored atlas colors, masks and motifs are in paint_atlas.py; it samples no input PNGs.

model_preview.py is an optional Pillow/NumPy orthographic 3D reviewer by consuming Java-UV-derived box geometry, with side folded, top gliding and an independent flight phase in simulated darkness. It is not Forge: unlike the game pipeline it represents fixed pose snapshots and an approximate lighting environment. It is not an animation-performance, shader-pack or exact gameplay test. See the separate game test findings for actual Forge runs.
