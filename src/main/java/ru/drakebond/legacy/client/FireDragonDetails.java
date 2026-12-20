package ru.drakebond.legacy.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Original Fire-only horn, cheek and toe details. Generated from tools/dragon_art/fire_detail_def.py. */
final class FireDragonDetails {
    private FireDragonDetails() {}
    static void head(PartDefinition mount) {
        var horn_r = mount.addOrReplaceChild("fire_horn_r", CubeListBuilder.create().texOffs(194, 112).addBox(-2.5f, -2.5f, -1.5f, 5f, 5f, 6f),
                PartPose.offsetAndRotation(-5.7f, -6.8f, -1.7f, 0.4712389f, -0.6283185f, 0f));
        var horn_r_shaft = horn_r.addOrReplaceChild("fire_horn_r_shaft", CubeListBuilder.create().texOffs(218, 112).addBox(-1.5f, -1.5f, -0.35f, 3f, 3f, 7f),
                PartPose.offsetAndRotation(0f, 0f, 3.8f, 0.05235988f, -0.1396263f, 0f));
        var horn_r_blade = horn_r_shaft.addOrReplaceChild("fire_horn_r_blade", CubeListBuilder.create().texOffs(240, 112).addBox(-1f, -1f, -0.4f, 2f, 2f, 5f),
                PartPose.offsetAndRotation(0f, 0f, 6.1f, 0.3316126f, 0.3141593f, 0f));
        var horn_r_tip = horn_r_blade.addOrReplaceChild("fire_horn_r_tip", CubeListBuilder.create().texOffs(240, 123).addBox(-0.5f, -0.5f, -0.3f, 1f, 1f, 3f),
                PartPose.offsetAndRotation(0f, 0f, 4f, 0.2443461f, 0.1745329f, 0f));
        var cheek_r = mount.addOrReplaceChild("fire_cheek_r", CubeListBuilder.create().texOffs(194, 125).addBox(-1f, -1.5f, -2.3f, 2f, 3f, 7f),
                PartPose.offsetAndRotation(-7.7f, -4f, -1.8f, 0.1396263f, -0.1745329f, -0.08726646f));
        var horn_l = mount.addOrReplaceChild("fire_horn_l", CubeListBuilder.create().texOffs(194, 112).addBox(-2.5f, -2.5f, -1.5f, 5f, 5f, 6f),
                PartPose.offsetAndRotation(5.7f, -6.8f, -1.7f, 0.4712389f, 0.6283185f, 0f));
        var horn_l_shaft = horn_l.addOrReplaceChild("fire_horn_l_shaft", CubeListBuilder.create().texOffs(218, 112).addBox(-1.5f, -1.5f, -0.35f, 3f, 3f, 7f),
                PartPose.offsetAndRotation(0f, 0f, 3.8f, 0.05235988f, 0.1396263f, 0f));
        var horn_l_blade = horn_l_shaft.addOrReplaceChild("fire_horn_l_blade", CubeListBuilder.create().texOffs(240, 112).addBox(-1f, -1f, -0.4f, 2f, 2f, 5f),
                PartPose.offsetAndRotation(0f, 0f, 6.1f, 0.3316126f, -0.3141593f, 0f));
        var horn_l_tip = horn_l_blade.addOrReplaceChild("fire_horn_l_tip", CubeListBuilder.create().texOffs(240, 123).addBox(-0.5f, -0.5f, -0.3f, 1f, 1f, 3f),
                PartPose.offsetAndRotation(0f, 0f, 4f, 0.2443461f, -0.1745329f, 0f));
        var cheek_l = mount.addOrReplaceChild("fire_cheek_l", CubeListBuilder.create().texOffs(194, 125).addBox(-1f, -1.5f, -2.3f, 2f, 3f, 7f),
                PartPose.offsetAndRotation(7.7f, -4f, -1.8f, 0.1396263f, 0.1745329f, 0.08726646f));
    }

    static void fore(PartDefinition mount) {
        var toe_pad = mount.addOrReplaceChild("fire_toe_pad", CubeListBuilder.create().texOffs(194, 140).addBox(-4.5f, -2f, -5f, 9f, 4f, 5f),
                PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
        var outer = mount.addOrReplaceChild("fire_outer", CubeListBuilder.create().texOffs(194, 157).addBox(-1f, -1f, -3.55f, 2f, 2f, 4f),
                PartPose.offsetAndRotation(-2.85f, -0.35f, -3.55f, -0.08726646f, 0.1745329f, 0f));
        var outer_nail = outer.addOrReplaceChild("fire_outer_nail", CubeListBuilder.create().texOffs(210, 157).addBox(-1f, -0.9f, -2.8f, 2f, 2f, 3f),
                PartPose.offsetAndRotation(0f, 0f, -3.05f, 0.1919862f, 0.02617994f, 0f));
        var outer_tip = outer_nail.addOrReplaceChild("fire_outer_tip", CubeListBuilder.create().texOffs(222, 157).addBox(-0.5f, -0.6f, -1.85f, 1f, 1f, 2f),
                PartPose.offsetAndRotation(0f, 0f, -2.35f, 0.1745329f, 0f, 0f));
        var centre = mount.addOrReplaceChild("fire_centre", CubeListBuilder.create().texOffs(194, 157).addBox(-1f, -1f, -3.55f, 2f, 2f, 4f),
                PartPose.offsetAndRotation(0f, -0.35f, -4.55f, -0.08726646f, 0f, 0f));
        var centre_nail = centre.addOrReplaceChild("fire_centre_nail", CubeListBuilder.create().texOffs(210, 157).addBox(-1f, -0.9f, -2.8f, 2f, 2f, 3f),
                PartPose.offsetAndRotation(0f, 0f, -3.05f, 0.1919862f, 0f, 0f));
        var centre_tip = centre_nail.addOrReplaceChild("fire_centre_tip", CubeListBuilder.create().texOffs(222, 157).addBox(-0.5f, -0.6f, -1.85f, 1f, 1f, 2f),
                PartPose.offsetAndRotation(0f, 0f, -2.35f, 0.1745329f, 0f, 0f));
        var inner = mount.addOrReplaceChild("fire_inner", CubeListBuilder.create().texOffs(194, 157).addBox(-1f, -1f, -3.55f, 2f, 2f, 4f),
                PartPose.offsetAndRotation(2.85f, -0.35f, -3.55f, -0.08726646f, -0.1745329f, 0f));
        var inner_nail = inner.addOrReplaceChild("fire_inner_nail", CubeListBuilder.create().texOffs(210, 157).addBox(-1f, -0.9f, -2.8f, 2f, 2f, 3f),
                PartPose.offsetAndRotation(0f, 0f, -3.05f, 0.1919862f, -0.02617994f, 0f));
        var inner_tip = inner_nail.addOrReplaceChild("fire_inner_tip", CubeListBuilder.create().texOffs(222, 157).addBox(-0.5f, -0.6f, -1.85f, 1f, 1f, 2f),
                PartPose.offsetAndRotation(0f, 0f, -2.35f, 0.1745329f, 0f, 0f));
    }

    static void hind(PartDefinition mount) {
        var toe_pad = mount.addOrReplaceChild("fire_toe_pad", CubeListBuilder.create().texOffs(224, 140).addBox(-4.5f, -2f, -4f, 9f, 4f, 4f),
                PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
        var outer = mount.addOrReplaceChild("fire_outer", CubeListBuilder.create().texOffs(194, 157).addBox(-1f, -1f, -3.55f, 2f, 2f, 4f),
                PartPose.offsetAndRotation(-2.85f, -0.35f, -2.55f, -0.08726646f, 0.1745329f, 0f));
        var outer_nail = outer.addOrReplaceChild("fire_outer_nail", CubeListBuilder.create().texOffs(210, 157).addBox(-1f, -0.9f, -2.8f, 2f, 2f, 3f),
                PartPose.offsetAndRotation(0f, 0f, -3.05f, 0.1919862f, 0.02617994f, 0f));
        var outer_tip = outer_nail.addOrReplaceChild("fire_outer_tip", CubeListBuilder.create().texOffs(222, 157).addBox(-0.5f, -0.6f, -1.85f, 1f, 1f, 2f),
                PartPose.offsetAndRotation(0f, 0f, -2.35f, 0.1745329f, 0f, 0f));
        var centre = mount.addOrReplaceChild("fire_centre", CubeListBuilder.create().texOffs(194, 157).addBox(-1f, -1f, -3.55f, 2f, 2f, 4f),
                PartPose.offsetAndRotation(0f, -0.35f, -3.55f, -0.08726646f, 0f, 0f));
        var centre_nail = centre.addOrReplaceChild("fire_centre_nail", CubeListBuilder.create().texOffs(210, 157).addBox(-1f, -0.9f, -2.8f, 2f, 2f, 3f),
                PartPose.offsetAndRotation(0f, 0f, -3.05f, 0.1919862f, 0f, 0f));
        var centre_tip = centre_nail.addOrReplaceChild("fire_centre_tip", CubeListBuilder.create().texOffs(222, 157).addBox(-0.5f, -0.6f, -1.85f, 1f, 1f, 2f),
                PartPose.offsetAndRotation(0f, 0f, -2.35f, 0.1745329f, 0f, 0f));
        var inner = mount.addOrReplaceChild("fire_inner", CubeListBuilder.create().texOffs(194, 157).addBox(-1f, -1f, -3.55f, 2f, 2f, 4f),
                PartPose.offsetAndRotation(2.85f, -0.35f, -2.55f, -0.08726646f, -0.1745329f, 0f));
        var inner_nail = inner.addOrReplaceChild("fire_inner_nail", CubeListBuilder.create().texOffs(210, 157).addBox(-1f, -0.9f, -2.8f, 2f, 2f, 3f),
                PartPose.offsetAndRotation(0f, 0f, -3.05f, 0.1919862f, -0.02617994f, 0f));
        var inner_tip = inner_nail.addOrReplaceChild("fire_inner_tip", CubeListBuilder.create().texOffs(222, 157).addBox(-0.5f, -0.6f, -1.85f, 1f, 1f, 2f),
                PartPose.offsetAndRotation(0f, 0f, -2.35f, 0.1745329f, 0f, 0f));
    }
}
