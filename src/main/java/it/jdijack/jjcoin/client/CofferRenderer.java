package it.jdijack.jjcoin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import it.jdijack.jjcoin.JJCoin;
import it.jdijack.jjcoin.block.CofferBlock;
import it.jdijack.jjcoin.block.CofferBlockEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws the coffer as a chest with an opening lid, like 1.12.2 RenderCoffer. The texture uses the pre-1.15 chest
 * layout, so the 1.12.2 ModelChest boxes and its upside-down transform are kept as they were.
 */
public class CofferRenderer implements BlockEntityRenderer<CofferBlockEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJCoin.id("coffer"), "main");
    private static final ResourceLocation TEXTURE = JJCoin.id("textures/model/coffer.png");

    private final ModelPart lid;
    private final ModelPart knob;
    private final ModelPart bottom;

    public CofferRenderer(BlockEntityRendererProvider.Context context) {
        ModelPart root = context.bakeLayer(LAYER);
        lid = root.getChild("lid");
        knob = root.getChild("knob");
        bottom = root.getChild("bottom");
    }

    /** 1.12.2 ModelChest. */
    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(0, 0).addBox(0.0F, -5.0F, -14.0F, 14.0F, 5.0F, 14.0F),
                PartPose.offset(1.0F, 7.0F, 15.0F));
        root.addOrReplaceChild("knob", CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, -2.0F, -15.0F, 2.0F, 4.0F, 1.0F),
                PartPose.offset(8.0F, 7.0F, 15.0F));
        root.addOrReplaceChild("bottom", CubeListBuilder.create().texOffs(0, 19).addBox(0.0F, 0.0F, 0.0F, 14.0F, 10.0F, 14.0F),
                PartPose.offset(1.0F, 6.0F, 1.0F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void render(CofferBlockEntity coffer, float partialTick, PoseStack poseStack, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        BlockState state = coffer.getBlockState();
        Direction facing = state.hasProperty(CofferBlock.FACING) ? state.getValue(CofferBlock.FACING) : Direction.SOUTH;
        float yRot = switch (facing) {
            case NORTH -> 180.0F;
            case WEST -> 90.0F;
            case EAST -> -90.0F;
            default -> 0.0F;
        };

        poseStack.pushPose();
        poseStack.translate(0.0F, 1.0F, 1.0F);
        poseStack.scale(1.0F, -1.0F, -1.0F);
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(yRot));
        poseStack.translate(-0.5F, -0.5F, -0.5F);

        float open = 1.0F - coffer.getOpenness(partialTick);
        open = 1.0F - open * open * open;
        lid.xRot = -(open * Mth.HALF_PI);
        knob.xRot = lid.xRot;

        VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutout(TEXTURE));
        lid.render(poseStack, consumer, packedLight, packedOverlay);
        knob.render(poseStack, consumer, packedLight, packedOverlay);
        bottom.render(poseStack, consumer, packedLight, packedOverlay);
        poseStack.popPose();
    }
}
