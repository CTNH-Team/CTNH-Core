package io.github.cpearl0.ctnhcore.client.renderer;

import io.github.cpearl0.ctnhcore.common.machine.multiblock.electric.RoboticAssemblyLineMachine;

import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import com.mo_guang.ctpp.common.machine.arm.ArmAnimation.Frame;
import com.mo_guang.ctpp.common.machine.arm.ArmAnimation.Pose;
import com.mo_guang.ctpp.common.machine.arm.ElectricArmMachine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;

import java.util.HashMap;
import java.util.Map;

/** The arm poses, moving workpiece and belt UVs all sample the same GT recipe clock. */
public final class AssemblyLineAnimation {

    public interface Segment {

        AssemblyLineAnimation ctnhcore$animation();

        void ctnhcore$animation(AssemblyLineAnimation animation);
    }

    private static final float DROP = .30f;
    private static final float ADVANCE = .78f;
    private static final float SURFACE = 13 / 16f + .006f;
    private final Map<BlockPos, Stroke> strokes = new HashMap<>();
    private final GTRecipe recipe;
    private final CompoundTag samples;
    private final Direction travel;
    private final BlockPos firstBelt;
    private final BeltBlockEntity[] segments;
    private final ItemStack[] parts;
    private final ItemStack result;
    private final float spacing;
    private volatile long elapsed;

    public AssemblyLineAnimation(RoboticAssemblyLineMachine line, GTRecipe recipe, int stations, CompoundTag samples) {
        this.recipe = recipe;
        this.samples = samples;
        segments = new BeltBlockEntity[stations];
        parts = new ItemStack[stations];
        Direction front = line.getFrontFacing();
        travel = line.travel();
        firstBelt = line.beltPosition(0);
        var inputs = recipe.getInputContents(ItemRecipeCapability.CAP);
        var outputs = recipe.getOutputContents(ItemRecipeCapability.CAP);
        result = outputs.isEmpty() ? ItemStack.EMPTY : first(outputs.get(0).getItems());
        int layers = 0;
        for (int i = 0; i < stations; i++) {
            parts[i] = ItemStack.of(samples.getCompound(Integer.toString(i)));
            // On a world reload GT may resume a recipe whose inputs have already been consumed.
            if (samples.isEmpty() && i < inputs.size()) parts[i] = first(inputs.get(i).getItems());
            if (!parts[i].isEmpty()) layers++;
        }
        spacing = Math.min(.095f, .72f / Math.max(1, layers));
        int loaded = 0;
        for (int i = 0; i < stations; i++) {
            BlockPos belt = firstBelt.relative(travel, i);
            BlockPos near = belt.relative(front);
            BlockPos far = belt.relative(front.getOpposite());
            if (!parts[i].isEmpty()) loaded++;
            if (loaded == 0) continue;
            Vec3 top = Vec3.atBottomCenterOf(belt).add(0, SURFACE + loaded * spacing, 0);
            if (!parts[i].isEmpty()) {
                // Keep pickup and delivery on the same centerline so the base never turns.
                Vec3 bus = Vec3.atBottomCenterOf(belt).relative(front, 1.5).add(0, 1, 0);
                strokes.put(far, new Stroke(i, Pose.target(far, bus, front, false),
                        Pose.target(far, top.add(0, -spacing / 2, 0), Direction.DOWN, false),
                        .01f, .12f, DROP, .40f, parts[i]));
            }
            tap(near, i, top.relative(front, .12), false, .42f);
            tap(near.above(3), i, top.relative(front, .10), true, .54f);
            tap(far.above(3), i, top, true, .66f);
        }
    }

    private static ItemStack first(ItemStack[] stacks) {
        return stacks.length == 0 ? ItemStack.EMPTY : stacks[0].copyWithCount(1);
    }

    private void tap(BlockPos pos, int station, Vec3 point, boolean ceiling, float contact) {
        Pose raised = Pose.target(pos, point.add(0, .32, 0), Direction.DOWN, ceiling);
        Pose down = Pose.target(pos, point, Direction.DOWN, ceiling);
        strokes.put(pos, new Stroke(station, raised, down, contact - .115f, contact - .055f, contact,
                contact + .11f, ItemStack.EMPTY));
    }

    public boolean matches(GTRecipe current, int count, CompoundTag currentSamples) {
        return recipe == current && segments.length == count && samples == currentSamples;
    }

    public void tick(RoboticAssemblyLineMachine line, long started) {
        var level = line.getLevel();
        elapsed = level.getGameTime() - started;
        for (int i = 0; i < segments.length; i++) {
            if (segments[i] != null && !segments[i].isRemoved()) continue;
            BlockPos pos = firstBelt.relative(travel, i);
            if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof BeltBlockEntity belt) {
                segments[i] = belt;
                ((Segment) belt).ctnhcore$animation(this);
            }
        }
    }

    public void detach() {
        for (var belt : segments) {
            if (belt instanceof Segment segment && segment.ctnhcore$animation() == this) {
                segment.ctnhcore$animation(null);
            }
        }
    }

    private float progress(float partialTick) {
        return Mth.clamp((elapsed + partialTick) * segments.length / Math.max(1, recipe.duration), 0, segments.length);
    }

    // Exactly one block of travel between stops. Both endpoints are stationary.
    private static float displacement(float time) {
        return ease(time, ADVANCE, 1);
    }

    public float scroll(Direction facing, float partialTick) {
        float progress = progress(partialTick);
        float distance = displacement(progress - (int) progress);
        return travel == facing ? distance : -distance;
    }

    public static Frame rest(BlockPos arm, BlockPos belt) {
        boolean ceiling = arm.getY() > belt.getY();
        Vec3 center = Vec3.atBottomCenterOf(belt).add(0, SURFACE, 0);
        float yaw = Pose.target(arm, center, Direction.DOWN, ceiling).base();
        // Fold clear of the moving stack. Inverting the base also reverses the wrist pitch.
        return new Frame(new Pose(yaw, 145, 45, ceiling ? 99 : -7), ItemStack.EMPTY);
    }

    public Frame frame(ElectricArmMachine arm, float partialTick, Frame rest) {
        Stroke stroke = strokes.get(arm.getPos());
        return stroke == null ? rest : stroke.sample(progress(partialTick) - stroke.station, rest);
    }

    /** Called once from the Create belt controller, including when placed opposite to line travel. */
    public void render(BeltBlockEntity belt, float partialTick, PoseStack pose, MultiBufferSource buffers, int light,
                       int overlay) {
        float progress = progress(partialTick);
        int index = (int) progress;
        if (index >= segments.length) return;
        float time = progress - index;
        Vec3 offset = Vec3.atBottomCenterOf(firstBelt).subtract(Vec3.atLowerCornerOf(belt.getBlockPos()))
                .relative(travel, index + displacement(time));
        pose.pushPose();
        pose.translate(offset.x, SURFACE, offset.z);
        if (index == parts.length - 1 && time >= ADVANCE && !result.isEmpty()) {
            draw(result, 0, .24f, pose, buffers, light, overlay);
        } else {
            int layer = 0;
            for (int i = 0; i <= index; i++) {
                if (parts[i].isEmpty() || i == index && time < DROP) continue;
                draw(parts[i], layer++, spacing, pose, buffers, light, overlay);
            }
        }
        pose.popPose();
    }

    private static void draw(ItemStack stack, int layer, float height, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        var mc = Minecraft.getInstance();
        var renderer = mc.getItemRenderer();
        var model = renderer.getModel(stack, mc.level, null, 0);
        pose.pushPose();
        pose.translate(0, height * (layer + .5f), 0);
        pose.mulPose(Axis.YP.rotationDegrees(layer * 17f));
        if (model.isGui3d()) {
            pose.scale(.48f, height * 1.85f, .48f);
        } else {
            pose.scale(.56f, Math.min(.7f, height * 14), .56f);
            pose.mulPose(Axis.XP.rotationDegrees(90));
        }
        renderer.render(stack, ItemDisplayContext.FIXED, false, pose, buffers, light, overlay, model);
        pose.popPose();
    }

    private static float ease(float t, float a, float b) {
        float x = Mth.clamp((t - a) / (b - a), 0, 1);
        return x * x * (3 - 2 * x);
    }

    private record Stroke(int station, Pose from, Pose to, float start, float pickup, float drop, float end,
                          ItemStack item) {

        Frame sample(float time, Frame rest) {
            if (time < start || time >= end) return rest;
            if (time < pickup) return new Frame(rest.pose().lerp(from, ease(time, start, pickup)), ItemStack.EMPTY);
            if (time >= drop) return new Frame(to.lerp(rest.pose(), ease(time, drop, end)), ItemStack.EMPTY);
            return new Frame(from.lerp(to, ease(time, pickup, drop)), item);
        }
    }
}
