package mmt007.mods.slingshots.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mmt007.mods.slingshots.SItems;
import mmt007.mods.slingshots.world.item.SlingshotItem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Shadow
    public abstract void renderItem(LivingEntity livingEntity, ItemStack itemStack, ItemDisplayContext itemDisplayContext, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int i);

    @Shadow
    protected abstract void applyItemArmTransform(PoseStack poseStack, HumanoidArm humanoidArm, float f);

    @Inject(
        method = "renderArmWithItem",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getUseAnimation()Lnet/minecraft/world/item/ItemUseAnimation;"
        ),
        cancellable = true
    )
    private void slingshotAnimation(
        AbstractClientPlayer player,
        float partialTick, float g, InteractionHand interactionHand,
        float h, ItemStack itemStack, float equipProgress,
        PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
        int j, CallbackInfo ci
    ){
        if (!itemStack.is(SItems.SLINGSHOT)) return;
        ci.cancel();

        poseStack.pushPose();

        poseStack.translate(0, -0.46, -0.75);
        poseStack.mulPose(Axis.XP.rotationDegrees(20));

        float maxUse = itemStack.getUseDuration(player);
        float useTime = maxUse - (player.getUseItemRemainingTicks() - partialTick + 1);

        float pull = useTime / 20;
        pull = (pull * pull + pull * 2) / 3;
        pull = Mth.clamp(pull, 0, 1);

        if (pull > 1) pull = 1;

        if (pull > 0) {
            float bob = Mth.sin((useTime - 0.1) * 1.3);
            float bobScale = pull - 0.1f;
            float offset = bob * bobScale;

            poseStack.translate(0, offset * 0.004, 0);
        }

        /* Ammo Renderer */ {
            var projectile = ((SlingshotItem) itemStack.getItem()).getProjectile(player);
            poseStack.pushPose();

            float offset;
            if (pull < 0.55) offset = 0.01f;
            else if (pull < 0.8) offset = 0.05f;
            else offset = 0.1f;

            poseStack.translate(0,0.35,0.05 + offset);
            poseStack.scale(0.25f, 0.25f, 0.25f);

            this.renderItem(
                player, projectile,
                ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                poseStack, submitNodeCollector, j
            );

            poseStack.popPose();
        }

        this.renderItem(
            player, itemStack,
            ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
            poseStack, submitNodeCollector, j
        );

        poseStack.popPose();
    }
}
