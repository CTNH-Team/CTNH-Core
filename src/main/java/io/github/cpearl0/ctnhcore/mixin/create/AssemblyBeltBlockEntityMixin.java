package io.github.cpearl0.ctnhcore.mixin.create;

import io.github.cpearl0.ctnhcore.client.renderer.AssemblyLineAnimation;

import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = BeltBlockEntity.class, remap = false)
public class AssemblyBeltBlockEntityMixin implements AssemblyLineAnimation.Segment {

    @Unique
    private volatile AssemblyLineAnimation ctnhcore$line;

    @Override
    public AssemblyLineAnimation ctnhcore$animation() {
        return ctnhcore$line;
    }

    @Override
    public void ctnhcore$animation(AssemblyLineAnimation animation) {
        ctnhcore$line = animation;
    }
}
