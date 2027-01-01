package io.github.cpearl0.ctnhcore.mixin.create;

import io.github.cpearl0.ctnhcore.client.renderer.AssemblyLineAnimation.Segment;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltPart;
import com.simibubi.create.content.kinetics.belt.BeltRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BeltRenderer.class, remap = false)
public class AssemblyBeltRendererMixin {

    // Create's non-instanced path computes UVs from speed * time / (31.5 * 16).
    // Substitute a unit scroll and the displacement, without changing kinetic network speed.
    @ModifyExpressionValue(method = "renderSafe",
                           at = @At(value = "INVOKE",
                                    target = "Lcom/simibubi/create/content/kinetics/belt/BeltBlockEntity;getSpeed()F"))
    private float ctnhcore$unitSpeed(float original, @Local(argsOnly = true) BeltBlockEntity belt) {
        if (((Segment) belt).ctnhcore$animation() == null) return original;
        Direction facing = belt.getBlockState().getValue(BeltBlock.HORIZONTAL_FACING);
        return 31.5f * 16 * facing.getAxisDirection().getStep() * (facing.getAxis() == Direction.Axis.X ? -1 : 1);
    }

    @ModifyExpressionValue(method = "renderSafe",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/createmod/catnip/animation/AnimationTickHolder;getRenderTime(Lnet/minecraft/world/level/LevelAccessor;)F"))
    private float ctnhcore$scroll(float original, @Local(argsOnly = true) BeltBlockEntity belt,
                                  @Local(argsOnly = true) float partialTick) {
        var line = ((Segment) belt).ctnhcore$animation();
        return line == null ? original :
                line.scroll(belt.getBlockState().getValue(BeltBlock.HORIZONTAL_FACING), partialTick);
    }

    @Inject(method = "renderItems", at = @At("HEAD"))
    private void ctnhcore$workpiece(BeltBlockEntity belt, float partialTick, PoseStack pose, MultiBufferSource buffers,
                                    int light, int overlay, CallbackInfo ci) {
        var line = ((Segment) belt).ctnhcore$animation();
        if (line != null && belt.getBlockState().getValue(BeltBlock.PART) == BeltPart.START) {
            line.render(belt, partialTick, pose, buffers, light, overlay);
        }
    }
}
