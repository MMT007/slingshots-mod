package mmt007.mods.slingshots.mixin.client;

import mmt007.mods.slingshots.SItems;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(HumanoidModel.class)
public class HumanoidModelMixin<T extends HumanoidRenderState> {

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void slingshotPose(T state, CallbackInfo ci) {
        if (!state.isUsingItem) return;

        var stack = state.getUseItemStackForArm(state.mainArm);
        if (!stack.is(SItems.SLINGSHOT)) return;

        var self = (HumanoidModel<?>) (Object) this;

        // Determine which arm is pulling
        var mainArm = state.mainArm;
        var frameArm = self.getArm(mainArm);
        var pullArm  = self.getArm(mainArm.getOpposite());
        var direction = mainArm == HumanoidArm.RIGHT ? 1f : -1f;

        // Compute pull progress
        float pull = state.ticksUsingItem / 20;
        pull = (pull * pull + pull * 2) / 3;
        pull = Mth.clamp(pull, 0, 1);

        var headX = self.head.xRot * 0.5f;
        var headY = self.head.yRot * 0.25f;

        // Aim both arms toward head
        frameArm.xRot = -1.2f + headX;
        frameArm.yRot = headY * 2 - 0.4f * direction;

        pullArm.xRot = -2f + headX;

        // Pulling arm goes further back as charge increases
        pullArm.yRot = headY - (0.6F + pull * 0.4F) * -direction;

        // Slight torso twist for realism
        self.body.yRot = self.head.yRot * 0.2F;
    }
}

