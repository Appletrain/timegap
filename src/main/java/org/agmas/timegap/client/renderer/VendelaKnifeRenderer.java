package org.agmas.timegap.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.agmas.timegap.content.entity.VendelaKnifeEntity;
import org.agmas.timegap.init.ModItems;

/**
 * 悬念飞刀渲染：飞行时朝向朝下，反弹后开始绕自身轴旋转。
 */
public class VendelaKnifeRenderer extends EntityRenderer<VendelaKnifeEntity> {

    private static final ResourceLocation TEX =
            ResourceLocation.fromNamespaceAndPath("timegap", "textures/item/vendela_knife.png");

    private static final float SPIN_DEGREES_PER_SECOND = 720.0F;

    public VendelaKnifeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(VendelaKnifeEntity entity) {
        return TEX;
    }

    @Override
    public void render(VendelaKnifeEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        ItemStack stack = ModItems.VENDELA_KNIFE.getDefaultInstance();
        poseStack.pushPose();
        // 反弹之后才开始转：从首次反弹那一 tick 起算，速度不影响转速
        if (entity.isBounced()) {
            float elapsed = (entity.tickCount - entity.getBounceTick()) + partialTick;
            float spin = elapsed * (SPIN_DEGREES_PER_SECOND / 20.0F);
            // 绕飞行方向滚，不跟世界坐标轴走；速度趋零时退回竖直轴，避免零向量
            Vec3 motion = entity.getDeltaMovement();
            Vector3f axis = new Vector3f(0.0F, 1.0F, 0.0F);
            if (motion.lengthSqr() > 1.0E-8D) {
                Vec3 unit = motion.normalize();
                axis.set((float) unit.x, (float) unit.y, (float) unit.z);
            }
            poseStack.mulPose(Axis.of(axis).rotationDegrees(spin));
        }
        // 负号方向错误：原版 ArrowRenderer 是正号，用 lerp(yRotO, yRot, partialTick) 插值
        float yaw = Mth.lerp(partialTick, entity.yRotO, entity.getYRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
        poseStack.scale(1.2F, 1.2F, 1.2F);
        Minecraft.getInstance().getItemRenderer().renderStatic(
                stack, ItemDisplayContext.GROUND, 0, packedLight, poseStack, bufferSource,
                entity.level(), OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

}
