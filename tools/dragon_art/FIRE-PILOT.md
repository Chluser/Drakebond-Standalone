> Historical design notes of the prior Fire-only edition. All breeds now use this mesh; see SHARED-MODEL.md.

# Drakebond • Fire / model 01

Source base: original eight-breed atlases, SHA-256 `0c0844afdf7f6ae3166f47e1f9076d5d014799a1c8473617db54272c007b9d1a`. Fire opts in with the optional, default-false `fire_details` model property. No game rules, resizing, AI, animator, renderer, packets, hit boxes, mount controls or saddle attachment were changed. Authorship of the retained base model and the licences in the project remain in force.

The four-piece horns start in the head, sweep out and back, and change pitch as they taper. Low cheek plates follow the sides of the skull. The fore/hind legs keep all four animated joints; the original fused toe box is replaced by a smaller pad and three splayed toes, each with a separate tapering nail. The new child meshes inherit the same head and toe-joint transforms used in the game. New UV islands are disjoint from the previous atlas faces. The little nail-like band previously painted across the Fire foot is now dark hide so it doesn't compete with the individual claws. The shared death texture only gained texels on previously unused UV islands; this does not change rendering of the other breeds. The original source geometry is derivative of Dragon Mounts: Legacy; visible alterations do not remove its existing attribution or license.

## Reproduce from the source directory
* `python3 tools/dragon_art/fire_detail_def.py` reproduces the exact FireDragonDetails.java included here.
* `python3 tools/dragon_art/paint_atlas.py` rebuilds all breed surfaces and dissolution mask from scratch.
* `python3 tools/dragon_art/verify_art.py --rebuild --base-zip /path/to/Drakebond-2.0.0-alpha.2-Original-Breed-Atlases-source.zip`: byte-identical reproduced materials; compare all original inputs to predecessor.
* `python3 tools/dragon_art/test_fire_pilot.py`: checks 100 attachment overlaps and 464 clearances using oriented boxes across representative stand and glide poses. Confirms mirror placement, Fire-only flag, dedicated UV coverage and no unintended emissive/saddle pixels. These are geometric, not gameplay checks.
* `python3 tools/dragon_art/fire_pilot_preview.py Fire-study.png`: creates five fixed views on a studio backdrop from the model's authored cube definitions and atlas; head and foot close-ups isolate the respective assembly. This is a 3D model render, not a gameplay screenshot.
* Separately, the bundled Java 17 gameplay balance regression passed 9,527 assertions. No release binary is included.
