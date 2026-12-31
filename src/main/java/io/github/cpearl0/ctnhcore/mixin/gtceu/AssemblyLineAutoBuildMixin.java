package io.github.cpearl0.ctnhcore.mixin.gtceu;

import io.github.cpearl0.ctnhcore.common.machine.multiblock.electric.RoboticAssemblyLineMachine;

import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.pattern.MultiblockState;

import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlockPattern.class, remap = false)
public abstract class AssemblyLineAutoBuildMixin {

    @Shadow
    @Final
    public int[][] aisleRepetitions;

    @Inject(method = "autoBuild", at = @At("RETURN"))
    private void ctnhcore$connectBelt(Player player, MultiblockState state, CallbackInfo ci) {
        if (state.getController() instanceof RoboticAssemblyLineMachine line) {
            line.connectTerminalBelt(aisleRepetitions[3][0]);
        }
    }
}
