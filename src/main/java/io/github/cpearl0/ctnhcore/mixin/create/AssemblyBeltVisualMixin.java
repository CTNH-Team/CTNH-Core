package io.github.cpearl0.ctnhcore.mixin.create;

import io.github.cpearl0.ctnhcore.client.renderer.AssemblyLineAnimation.Segment;

import com.simibubi.create.content.kinetics.base.KineticBlockEntityVisual;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltVisual;
import com.simibubi.create.content.processing.burner.ScrollInstance;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = BeltVisual.class, remap = false)
public abstract class AssemblyBeltVisualMixin extends KineticBlockEntityVisual<BeltBlockEntity>
                                              implements SimpleDynamicVisual {

    @Shadow
    @Final
    protected ScrollInstance[] belts;
    @Unique
    private boolean ctnhcore$controlled;

    protected AssemblyBeltVisualMixin(VisualizationContext context, BeltBlockEntity belt, float partialTick) {
        super(context, belt, partialTick);
    }

    @Override
    public void beginFrame(Context context) {
        var line = ((Segment) blockEntity).ctnhcore$animation();
        if (line == null) {
            if (ctnhcore$controlled) update(context.partialTick());
            ctnhcore$controlled = false;
            return;
        }
        ctnhcore$controlled = true;
        float distance = line.scroll(blockState.getValue(BeltBlock.HORIZONTAL_FACING), context.partialTick());
        for (int i = 0; i < belts.length; i++) {
            var instance = belts[i];
            float offset = distance + (i == 0 ? BeltVisual.SCROLL_OFFSET_BOTTOM : 0);
            if (instance.speedV != 0 || instance.offsetV != offset) {
                instance.speed(0, 0).offset(0, offset).setChanged();
            }
        }
    }
}
