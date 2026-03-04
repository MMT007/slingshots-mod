package mmt007.mods.slingshots.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mmt007.mods.slingshots.world.entity.SlingProjectile;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import org.jspecify.annotations.NonNull;

public class SlingProjectileEntityRenderer extends EntityRenderer<SlingProjectile, SlingProjectileRendererState> {
    private final ItemModelResolver itemModelResolver;

    public SlingProjectileEntityRenderer(EntityRendererProvider.Context context) {
        super(context);

        this.itemModelResolver = context.getItemModelResolver();
    }

    public SlingProjectileRendererState createRenderState() {
        return new SlingProjectileRendererState();
    }
    public void extractRenderState(SlingProjectile entity, SlingProjectileRendererState state, float f) {
        super.extractRenderState(entity, state, f);

        this.itemModelResolver.updateForNonLiving(state.item, entity.getItem(), ItemDisplayContext.GROUND, entity);
        state.xRot = entity.getXRot();
        state.yRot = entity.getYRot();
    }

    @Override
    public void submit(
        @NonNull SlingProjectileRendererState state,
        PoseStack poseStack,
        @NonNull SubmitNodeCollector submitNodeCollector,
        @NonNull CameraRenderState cameraRenderState
    ) {
        poseStack.pushPose();

        poseStack.scale(1.0f, 1.0f, 1.0f);

        poseStack.mulPose(Axis.YP.rotationDegrees(state.yRot));
        poseStack.mulPose(Axis.XP.rotationDegrees(state.xRot));

        state.item.submit(
            poseStack,
            submitNodeCollector,
            state.lightCoords,
            OverlayTexture.NO_OVERLAY,
            state.outlineColor
        );

        poseStack.popPose();
    }
}

