package pl.autofarm.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.autofarm.config.FarmConfig;

/** Własne animacje machania + pozycja/skala przedmiotu w ręce (pierwsza osoba). */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {

    @Inject(method = "applyItemArmTransform", at = @At("TAIL"), require = 0)
    private void autofarm$viewmodel(PoseStack poseStack, HumanoidArm arm, float equipProgress, CallbackInfo ci) {
        FarmConfig c = FarmConfig.get();
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        if (c.itemX != 0 || c.itemY != 0 || c.itemZ != 0) {
            poseStack.translate(side * c.itemX, c.itemY, c.itemZ);
        }
        if (c.itemScale != 1.0) {
            float s = (float) c.itemScale;
            poseStack.scale(s, s, s);
        }
    }

    @Inject(method = "applyItemArmAttackTransform", at = @At("HEAD"), cancellable = true, require = 0)
    private void autofarm$swing(PoseStack poseStack, HumanoidArm arm, float swing, CallbackInfo ci) {
        int mode = FarmConfig.get().swingMode;
        if (mode <= 0) return; // vanilla
        int i = arm == HumanoidArm.RIGHT ? 1 : -1;
        float sq = Mth.sin(swing * swing * Mth.PI);
        float sr = Mth.sin(Mth.sqrt(swing) * Mth.PI);

        switch (mode) {
            case 1 -> { // Smooth – miękkie, płynne machnięcie
                float e = Mth.sin(swing * Mth.PI);
                poseStack.translate(0, -0.08f * e, -0.05f * e);
                poseStack.mulPose(Axis.YP.rotationDegrees(i * (45f - 12f * e)));
                poseStack.mulPose(Axis.ZP.rotationDegrees(i * -14f * e));
                poseStack.mulPose(Axis.XP.rotationDegrees(-55f * e));
                poseStack.mulPose(Axis.YP.rotationDegrees(i * -45f));
            }
            case 2 -> { // Spin – obrót o 360°
                poseStack.mulPose(Axis.YP.rotationDegrees(i * 45f));
                poseStack.mulPose(Axis.XP.rotationDegrees(-swing * 360f));
                poseStack.mulPose(Axis.YP.rotationDegrees(i * -45f));
            }
            case 3 -> { // Slide – styl 1.7 "block-hit"
                poseStack.translate(i * 0.05f, 0.1f, -0.05f);
                poseStack.mulPose(Axis.YP.rotationDegrees(i * 45f));
                poseStack.mulPose(Axis.ZP.rotationDegrees(i * -sr * 25f));
                poseStack.mulPose(Axis.XP.rotationDegrees(-sr * 70f - 20f));
                poseStack.mulPose(Axis.YP.rotationDegrees(i * -45f));
            }
            case 4 -> { // Punch – pchnięcie do przodu
                poseStack.translate(0, 0.05f * sr, -0.35f * sr);
                poseStack.mulPose(Axis.YP.rotationDegrees(i * (45f - 10f * sq)));
                poseStack.mulPose(Axis.XP.rotationDegrees(-25f * sr));
                poseStack.mulPose(Axis.YP.rotationDegrees(i * -45f));
            }
            case 5 -> { // Swirl – zawirowanie wokół osi Z
                poseStack.mulPose(Axis.YP.rotationDegrees(i * 45f));
                poseStack.mulPose(Axis.ZP.rotationDegrees(i * -sr * 90f));
                poseStack.mulPose(Axis.XP.rotationDegrees(-sr * 40f));
                poseStack.mulPose(Axis.YP.rotationDegrees(i * -45f));
            }
            default -> { return; }
        }
        ci.cancel();
    }
}
