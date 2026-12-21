package ru.drakebond.legacy.client;

import ru.drakebond.legacy.accessors.ModelPartAccess;
import ru.drakebond.legacy.dragon.TameableDragon;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import org.jetbrains.annotations.Nullable;

import java.util.NoSuchElementException;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Generic model for all winged tetrapod dragons.
 *
 * @author Nico Bergemann <barracuda415 at yahoo.de>
 */
@SuppressWarnings("UnnecessaryLocalVariable")
public class DragonModel extends EntityModel<TameableDragon>
{
    // model constants
    public static final int NECK_SIZE = 10;
    public static final int TAIL_SIZE = 10;
    public static final int VERTS_NECK = 7;
    public static final int VERTS_TAIL = 12;
    public static final int HEAD_OFS = -16;

    // model parts
    public final ModelPart head;
    public final ModelPart neck;
    public final ModelPart neckScale;
    public final ModelPart tail;
    public final ModelPart tailHornLeft;
    public final ModelPart tailHornRight;
    public final ModelPart jaw;
    public final ModelPart body;
    public final ModelPart back;

    // [0][]: right fore  [1][]: right hind  [2][]: left fore  [3][]: left hind
    // [][0]: thigh       [][1]: crus        [][2]: foot       [][3]: toe
    public final ModelPart[][] legs = new ModelPart[4][4];

    // [0]: right  [1]: left
    public final ModelPart[] wingArms;
    public final ModelPart[] wingForearms;

    // [][0]: finger 1  [][1]: finger 2  [][2]: finger 3  [][3]: finger 4
    public final ModelPart[][] wingFingers = new ModelPart[2][4];


    // model attributes
    public final ModelPartProxy[] neckProxy = new ModelPartProxy[VERTS_NECK];
    public final ModelPartProxy[] tailProxy = new ModelPartProxy[VERTS_TAIL];

    public float size;

    public DragonModel(ModelPart root)
    {
        super(RenderType::entityCutout);

        this.body = root.getChild("body");
        this.back = body.getChild("back");
        this.neck = root.getChild("neck");
        this.neckScale = neck.getChild("neck_scale");
        this.head = root.getChild("head");
        this.jaw = head.getChild("jaw");
        this.tail = root.getChild("tail");
        this.tailHornRight = getNullableChild(tail, "right_tail_spike");
        this.tailHornLeft = getNullableChild(tail, "left_tail_spike");

        var rightWingArm = root.getChild("right_wing_arm");
        var leftWingArm = root.getChild("left_wing_arm");
        var rightWingForearm = rightWingArm.getChild("right_wing_forearm");
        var leftWingForearm = leftWingArm.getChild("left_wing_forearm");

        this.wingArms = new ModelPart[] {rightWingArm, leftWingArm};
        this.wingForearms = new ModelPart[] {rightWingForearm, leftWingForearm};

        for (int i = 1; i < 5; i++)
        {
            wingFingers[0][i - 1] = rightWingForearm.getChild("right_wing_finger_" + i);
            wingFingers[1][i - 1] = leftWingForearm.getChild("left_wing_finger_" + i);
        }

        for (int i = 0; i < legs.length; i++)
        {
            var right = i < 2;
            var dirName = right? "right_" : "left_";
            var type = i % 2 == 0? "fore_" : "hind_";
            var parts = new String[]{"thigh", "crus", "foot", "toe"};
            var parent = root;
            for (int j = 0; j < parts.length; j++)
                parent = legs[i][j] = parent.getChild(dirName + type + parts[j]);
        }

        // initialize model proxies
        for (int i = 0; i < neckProxy.length; i++) neckProxy[i] = new ModelPartProxy(neck);
        for (int i = 0; i < tailProxy.length; i++) tailProxy[i] = new ModelPartProxy(tail);

        if (tailHornRight != null)
            //noinspection ConstantConditions
            tailHornRight.visible = tailHornLeft.visible = false;
    }


    public static LayerDefinition createSharedBodyLayer()
    {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        buildBody(root);
        buildNeck(root);
        buildHead(root);
        buildTail(root);
        buildWings(root);
        buildLegs(root);

        return LayerDefinition.create(mesh, 256, 256);
    }

    private static void buildBody(PartDefinition root)
    {
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-12, 0, -16, 24, 24, 64)
                        .texOffs(0, 32).addBox(-1, -6, 10, 2, 6, 12).addBox(-1, -6, 30, 2, 6, 12),
                PartPose.offset(0, 4, 8));
        body.addOrReplaceChild("back", CubeListBuilder.create().texOffs(0, 32).addBox(-1, -6, -10, 2, 6, 12), PartPose.ZERO);
    }

    private static void buildNeck(PartDefinition root)
    {
        PartDefinition neck = root.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(112, 88).addBox(-5, -5, -5, NECK_SIZE, NECK_SIZE, NECK_SIZE), PartPose.ZERO);
        neck.addOrReplaceChild("neck_scale", CubeListBuilder.create().texOffs(0, 0).addBox(-1, -7, -3, 2, 4, 6), PartPose.ZERO);
    }

    private static void buildHead(PartDefinition root)
    {
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(56, 88).addBox(-6, -1, -8 + HEAD_OFS, 12, 5, 16) // upper jaw
                        .texOffs(0, 0).addBox(-8, -8, 6 + HEAD_OFS, 16, 16, 16) // upper head
                        .texOffs(48, 0).addBox(-5, -3, -6 + HEAD_OFS, 2, 2, 4) // nostril
                        .mirror().addBox(3, -3, -6 + HEAD_OFS, 2, 2, 4), // nostril
                PartPose.ZERO);
        FireDragonDetails.head(head);
        head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(0, 88).addBox(-6, 0, -16, 12, 4, 16), PartPose.offset(0, 4, 8 + HEAD_OFS));
    }

    private static void buildTail(PartDefinition root)
    {
        PartDefinition tail = root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(152, 88).addBox(-5, -5, -5, TAIL_SIZE, TAIL_SIZE, TAIL_SIZE), PartPose.ZERO);
        CubeListBuilder tailSpikeCube = CubeListBuilder.create().texOffs(0, 0).addBox(-1, -8, -3, 2, 4, 6);
        tail.addOrReplaceChild("left_tail_scale", tailSpikeCube, PartPose.rotation(0, 0, 0.785398f));
        tail.addOrReplaceChild("right_tail_scale", tailSpikeCube, PartPose.rotation(0, 0, -0.785398f));
    }

    private static void buildWings(PartDefinition root)
    {
        buildWing(root,false); // right wing
        buildWing(root, true); // left wing
    }

    private static void buildWing(PartDefinition root, boolean mirror)
    {
        var direction = mirror? "left_" : "right_";

        var wingArmCube = CubeListBuilder.create().mirror(mirror);
        centerMirroredBox(wingArmCube.texOffs(184, 76), mirror, -28, -3, -3, 28, 6, 6); // bone
        centerMirroredBox(wingArmCube.texOffs(116, 232), mirror, -28, 0, 2, 28, 0, 24); // skin

        var foreArmCube = centerMirroredBox(CubeListBuilder.create().mirror(mirror).texOffs(0, 164), mirror, -48, -2, -2, 48, 4, 4); // bone

        var shortSkinPos = mirrorXPos(-47, 0, 0, mirror);
        var arm = root.addOrReplaceChild(direction + "wing_arm", wingArmCube, mirrorXPos(-10, 5, 4, mirror));
        var foreArm = arm.addOrReplaceChild(direction + "wing_forearm", foreArmCube, mirrorXPos(-28, 0, 0, mirror));
        // The four panels fan out from the same joint. Give each a separate
        // front/back UV pair so a motif can cross the entire open wing.
        foreArm.addOrReplaceChild(direction + "wing_finger_1", finger(mirror, -48, 176, 48), shortSkinPos);
        foreArm.addOrReplaceChild(direction + "wing_finger_2", finger(mirror, 67, 0, 48), shortSkinPos);
        foreArm.addOrReplaceChild(direction + "wing_finger_3", finger(mirror, -48, 110, 48), shortSkinPos);
        foreArm.addOrReplaceChild(direction + "wing_finger_4", finger(mirror, -32, 224, 32), shortSkinPos);
    }

    private static CubeListBuilder finger(boolean mirror, int u, int v, int depth)
    {
        var cube = CubeListBuilder.create().mirror(mirror);
        centerMirroredBox(cube.texOffs(0, 172), mirror, -70, -1, -1, 70, 2, 2);
        return centerMirroredBox(cube.texOffs(u, v), mirror, -70, 0, 1, 70, 0, depth);
    }

    private static void buildLegs(PartDefinition root)
    {
        buildLeg(root, false, false); // front right
        buildLeg(root, true, false); // back right
        buildLeg(root, false, true); // front left
        buildLeg(root, true, true); // back left
    }

    private static void buildLeg(PartDefinition root, boolean hind, boolean mirror)
    {
        float baseLength = 26;
        var baseName = (mirror? "left_" : "right_") + (hind? "hind_" : "fore_");

        // thigh variables
        float thighPosX = -11;
        float thighPosY = 18;
        float thighPosZ = 4;

        int thighThick = 9;
        int thighLength = (int) (baseLength * (hind? 0.9f : 0.77f));

        if (hind)
        {
            thighThick++;
            thighPosY -= 5;
        }

        float thighOfs = -(thighThick / 2f);

        PartDefinition thigh = root.addOrReplaceChild(baseName + "thigh", CubeListBuilder.create().texOffs(144, hind? 194 : 164).addBox(thighOfs, thighOfs, thighOfs, thighThick, thighLength, thighThick), mirrorXPos(thighPosX, thighPosY, thighPosZ, mirror));

        // crus variables
        float crusPosX = 0;
        float crusPosY = thighLength + thighOfs;
        float crusPosZ = 0;

        int crusThick = thighThick - 2;
        int crusLength = (int) (baseLength * (hind? 0.7f : 0.8f));

        if (hind)
        {
            crusThick--;
            crusLength -= 2;
        }

        float crusOfs = -(crusThick / 2f);

        PartDefinition crus = thigh.addOrReplaceChild(baseName + "crus",
                CubeListBuilder.create().texOffs(184, hind? 194 : 164).addBox(crusOfs, crusOfs, crusOfs, crusThick, crusLength, crusThick),
                mirrorXPos(crusPosX, crusPosY, crusPosZ, mirror));

        // foot variables
        float footPosX = 0;
        float footPosY = crusLength + (crusOfs / 2f);
        float footPosZ = 0;

        int footWidth = crusThick + 2;
        int footHeight = 4;
        int footLength = (int) (baseLength * (hind? 0.67f : 0.34f));

        float footOfsX = -(footWidth / 2f);
        float footOfsY = -(footHeight / 2f);
        float footOfsZ = footLength * -0.75f;

        PartDefinition foot = crus.addOrReplaceChild(baseName + "foot",
                CubeListBuilder.create().texOffs(hind? 195 : 212, hind? 52 : 164).addBox(footOfsX, footOfsY, footOfsZ, footWidth, footHeight, footLength),
                mirrorXPos(footPosX, footPosY, footPosZ, mirror));

        // toe variables
        int toeWidth = footWidth;
        int toeHeight = footHeight;
        int toeLength = (int) (baseLength * (hind? 0.27f : 0.33f));

        float toePosX = 0;
        float toePosY = 0;
        float toePosZ = footOfsZ - (footOfsY / 2f);

        float toeOfsX = -(toeWidth / 2f);
        float toeOfsY = -(toeHeight / 2f);
        float toeOfsZ = -toeLength;

        var toe = foot.addOrReplaceChild(baseName + "toe", CubeListBuilder.create(),
                mirrorXPos(toePosX, toePosY, toePosZ, mirror));
        if (hind) FireDragonDetails.hind(toe);
        else FireDragonDetails.fore(toe);
    }

    @Override
    public void prepareMobModel(TameableDragon dragon, float pLimbSwing, float pLimbSwingAmount, float pPartialTick)
    {
        size = Math.min(dragon.getScale(), 1);
        dragon.getAnimator().setPartialTicks(pPartialTick);
    }

    @Override
    public void setupAnim(TameableDragon dragon, float pLimbSwing, float pLimbSwingAmount, float pAgeInTicks, float pNetHeadYaw, float pHeadPitch)
    {
        DragonAnimator animator = dragon.getAnimator();
        animator.setLook(pNetHeadYaw, pHeadPitch);
        animator.setMovement(pLimbSwing, pLimbSwingAmount * dragon.getScale());
        dragon.getAnimator().animate(this);
    }

    @Override
    public void renderToBuffer(PoseStack ps, VertexConsumer vertices, int pPackedLight, int pPackedOverlay, float pRed, float pGreen, float pBlue, float pAlpha)
    {
        body.render(ps, vertices, pPackedLight, pPackedOverlay, pRed, pGreen, pBlue, pAlpha);
        renderHead(ps, vertices, pPackedLight, pPackedOverlay, pRed, pGreen, pBlue, pAlpha);
        for (ModelPartProxy proxy : neckProxy)
            proxy.render(ps, vertices, pPackedLight, pPackedOverlay, pRed, pGreen, pBlue, pAlpha);
        for (ModelPartProxy proxy : tailProxy)
            proxy.render(ps, vertices, pPackedLight, pPackedOverlay, pRed, pGreen, pBlue, pAlpha);
        renderWings(ps, vertices, pPackedLight, pPackedOverlay, pRed, pGreen, pBlue, pAlpha);
        renderLegs(ps, vertices, pPackedLight, pPackedOverlay, pRed, pGreen, pBlue, pAlpha);
    }

    protected void renderHead(PoseStack ps, VertexConsumer vertices, int packedLight, int packedOverlay, float pRed, float pGreen, float pBlue, float pAlpha)
    {
        float headScale = 1.4f / (size + 0.4f);
        //noinspection DataFlowIssue
        ((ModelPartAccess) (Object) head).setRenderScale(headScale, headScale, headScale);
        head.render(ps, vertices, packedLight, packedOverlay, pRed, pGreen, pBlue, pAlpha);
    }

    public void renderWings(PoseStack ps, VertexConsumer vertices, int packedLight, int packedOverlay, float pRed, float pGreen, float pBlue, float pAlpha)
    {
        ps.pushPose();
        float wingScale = ru.drakebond.worldgen.boss.CrownPose.WING_SCALE;
        ps.scale(wingScale, wingScale, wingScale);
        wingArms[0].render(ps, vertices, packedLight, packedOverlay, pRed, pGreen, pBlue, pAlpha);
        wingArms[1].render(ps, vertices, packedLight, packedOverlay, pRed, pGreen, pBlue, pAlpha);
        ps.popPose();
    }

    protected void renderLegs(PoseStack ps, VertexConsumer vertices, int packedLight, int packedOverlay, float pRed, float pGreen, float pBlue, float pAlpha)
    {
        for (ModelPart[] leg : legs)
            leg[0].render(ps, vertices, packedLight, packedOverlay, pRed, pGreen, pBlue, pAlpha);
    }

    private static CubeListBuilder centerMirroredBox(CubeListBuilder builder, boolean mirror, float pOriginX, float pOriginY, float pOriginZ, float pDimensionX, float pDimensionY, float pDimensionZ)
    {
        if (mirror) pOriginX = 0;
        return builder.addBox(pOriginX, pOriginY, pOriginZ, pDimensionX, pDimensionY, pDimensionZ);
    }

    private static PartPose mirrorXPos(float x, float y, float z, boolean mirror)
    {
        if (mirror) x = -x;
        return PartPose.offset(x, y, z);
    }

    /**
     * Hacky workaround for getting model parts that may or may not exist.
     */
    @Nullable
    private static ModelPart getNullableChild(ModelPart parent, String child)
    {
        try
        {
            return parent.getChild(child);
        }
        catch (NoSuchElementException ignore)
        {
            return null;
        }
    }
}
