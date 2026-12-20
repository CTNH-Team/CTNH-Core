package io.github.cpearl0.ctnhcore.client.renderer;

import io.github.cpearl0.ctnhcore.CTNHCore;
import io.github.cpearl0.ctnhcore.client.renderer.ArkFxDraw.Col;
import io.github.cpearl0.ctnhcore.common.item.ArkOfHomoItem;
import io.github.cpearl0.ctnhcore.common.network.ArkOfHomoNetwork.Fx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.mojang.blaze3d.vertex.VertexConsumer;

import java.util.ArrayList;
import java.util.List;

/**
 * Client half of the Ark of Homo presentation. The server only sends timing beats; every
 * ribbon, star, constellation and fracture below is generated procedurally in world space.
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = CTNHCore.MODID, value = Dist.CLIENT)
public final class ArkOfHomoFxClient {

    private static final float TAU = (float) (Math.PI * 2d);
    private static final float GOLDEN_ANGLE = 2.3999632f;
    private static final List<FxEffect> EFFECTS = new ArrayList<>();
    private static ClientLevel trackedLevel;

    private ArkOfHomoFxClient() {}

    public static void handle(Fx fx) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        double now = level.getGameTime();
        switch (fx.event()) {
            case SLASH -> add(new SlashFx(fx, now));
            case THROW -> {
                removeBlade(fx.playerId());
                add(new BladeFx(fx, now));
            }
            case BLADE -> {
                for (FxEffect effect : EFFECTS) {
                    if (effect instanceof BladeFx blade && blade.playerId == fx.playerId()) {
                        blade.update(fx.position(), fx.direction());
                        break;
                    }
                }
            }
            case BLADE_END -> removeBlade(fx.playerId());
            case SNAP -> {
                removeBlade(fx.playerId());
                add(new SnapFx(fx, now));
            }
            case PARRY -> add(new ParryFx(fx, now));
            case PARRY_SUCCESS -> add(new ParrySuccessFx(fx, now));
            case BLOCK -> add(new ImpactFx(fx, now));
            case RIFT -> {
                add(new RiftFx(fx, now));
                if ((fx.data() & 0x100) != 0) add(new DashFx(fx, now));
            }
        }
    }

    private static void add(FxEffect effect) {
        if (EFFECTS.size() >= 512) EFFECTS.remove(0);
        EFFECTS.add(effect);
    }

    private static void removeBlade(int playerId) {
        EFFECTS.removeIf(effect -> effect instanceof BladeFx blade && blade.playerId == playerId);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        ClientLevel level = Minecraft.getInstance().level;
        if (level != trackedLevel) {
            EFFECTS.clear();
            trackedLevel = level;
        }
        if (level != null) {
            double now = level.getGameTime();
            EFFECTS.removeIf(effect -> effect.expired(now));
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) return;
        boolean ambient = hasChargedPlayer(level);
        if (EFFECTS.isEmpty() && !ambient) return;
        double time = level.getGameTime() + event.getPartialTick();
        List<FxEffect> ordered = new ArrayList<>(EFFECTS.size());
        for (FxEffect effect : EFFECTS) {
            if (!effect.expired(time)) ordered.add(effect);
        }
        if (ordered.isEmpty() && !ambient) return;
        Vec3 camera = event.getCamera().getPosition();
        ordered.sort((a, b) -> Double.compare(b.focus().distanceToSqr(camera), a.focus().distanceToSqr(camera)));
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(RenderType.lightning());
        ArkFxDraw draw = new ArkFxDraw(event.getPoseStack().last().pose(), event.getCamera(), consumer, time);
        for (FxEffect effect : ordered) {
            effect.render(draw, event.getPartialTick(), (float) (time - effect.startTick));
        }
        renderChargeAura(draw, level, event.getPartialTick(), time);
        buffers.endBatch(RenderType.lightning());
    }

    /** Small deterministic camera kick for the heavy beats. It never touches the player's actual rotation. */
    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || EFFECTS.isEmpty() || minecraft.isPaused()) return;
        double time = level.getGameTime() + event.getPartialTick();
        Vec3 camera = event.getCamera().getPosition();
        float yaw = 0f;
        float pitch = 0f;
        float roll = 0f;
        for (FxEffect effect : EFFECTS) {
            float strength = effect.shake((float) (time - effect.startTick));
            if (strength <= 0f) continue;
            double distanceSqr = effect.focus().distanceToSqr(camera);
            if (distanceSqr > 900d) continue;
            float attenuation = 1f / (1f + (float) distanceSqr / 196f);
            float phase = (float) (effect.startTick % 97d);
            float t = (float) time * 1.7f;
            yaw += Mth.sin(t * 1.31f + phase) * strength * attenuation;
            pitch += Mth.cos(t * 1.57f + phase * 0.73f) * strength * 0.8f * attenuation;
            roll += Mth.sin(t * 0.93f + phase * 0.31f) * strength * 0.55f * attenuation;
        }
        if (yaw != 0f) event.setYaw(event.getYaw() + yaw);
        if (pitch != 0f) event.setPitch(event.getPitch() + pitch);
        if (roll != 0f) event.setRoll(event.getRoll() + roll);
    }

    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        BladeFx blade = activeBlade(player.getId());
        if (blade == null) return;
        PlayerModel<?> model = event.getRenderer().getModel();

        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        float age = (float) (level.getGameTime() + event.getPartialTick() - blade.startTick);
        float blend = easeOutCubic(clamp01(age / 3f));
        float bodyYaw = player.yBodyRot * Mth.DEG_TO_RAD;
        float aimYaw = (float) Mth.atan2(-blade.aim.x, blade.aim.z);
        float yawDelta = aimYaw - bodyYaw;
        float yawOffset = (float) Math.atan2(Math.sin(yawDelta), Math.cos(yawDelta));
        float aimPitch = (float) Math.asin(Mth.clamp(blade.aim.y, -1d, 1d));
        float xRot = Mth.lerp(blend, 0.15f, Mth.HALF_PI - aimPitch);
        float yRot = Mth.lerp(blend, 0f, -yawOffset);

        if (player.getMainArm() == HumanoidArm.RIGHT) {
            model.rightArm.xRot = xRot;
            model.rightArm.yRot = yRot;
            model.rightArm.zRot = Mth.lerp(blend, -0.1f, -0.08f);
            model.rightSleeve.copyFrom(model.rightArm);
        } else {
            model.leftArm.xRot = xRot;
            model.leftArm.yRot = yRot;
            model.leftArm.zRot = Mth.lerp(blend, 0.1f, 0.08f);
            model.leftSleeve.copyFrom(model.leftArm);
        }
    }

    private static BladeFx activeBlade(int playerId) {
        for (FxEffect effect : EFFECTS) {
            if (effect instanceof BladeFx blade && blade.playerId == playerId) return blade;
        }
        return null;
    }

    public static boolean applyFirstPersonBladePose(
                                                    com.mojang.blaze3d.vertex.PoseStack poseStack,
                                                    LocalPlayer player,
                                                    HumanoidArm arm,
                                                    ItemStack stack,
                                                    float equipProgress) {
        if (arm != player.getMainArm() || !(stack.getItem() instanceof ArkOfHomoItem)) return false;
        BladeFx blade = activeBlade(player.getId());
        if (blade == null) return false;

        float age = (float) (player.level().getGameTime() - blade.startTick);
        float blend = easeOutCubic(clamp01(age / 3f));
        float side = arm == HumanoidArm.RIGHT ? 1f : -1f;
        float aimPitch = (float) Math.asin(Mth.clamp(blade.aim.y, -1d, 1d));

        poseStack.translate(side * (0.56f - equipProgress * 0.12f), -0.52f + equipProgress * 0.6f, -0.72f);
        poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(side * (12f + blend * 8f)));
        poseStack.mulPose(com.mojang.math.Axis.XP.rotation(aimPitch - 0.22f));
        return true;
    }

    private static boolean hasChargedPlayer(ClientLevel level) {
        for (AbstractClientPlayer player : level.players()) {
            ItemStack stack = player.getMainHandItem();
            if (stack.getItem() instanceof ArkOfHomoItem && ArkOfHomoItem.getCharge(stack) > 0) return true;
        }
        return false;
    }

    private static Vec3 directionOr(Vec3 vector, Vec3 fallback) {
        if (vector == null || vector.lengthSqr() < 1.0E-8) return fallback;
        return vector.normalize();
    }

    private static float clamp01(float value) {
        return Mth.clamp(value, 0f, 1f);
    }

    private static float easeOutCubic(float value) {
        float t = clamp01(value);
        float inv = 1f - t;
        return 1f - inv * inv * inv;
    }

    private static float easeInOutCubic(float value) {
        float t = clamp01(value);
        if (t < 0.5f) return 4f * t * t * t;
        float inv = -2f * t + 2f;
        return 1f - inv * inv * inv / 2f;
    }

    private static float easeOutQuint(float value) {
        float inv = 1f - clamp01(value);
        return 1f - inv * inv * inv * inv * inv;
    }

    private static float smooth(float edge0, float edge1, float value) {
        if (edge1 == edge0) return value >= edge1 ? 1f : 0f;
        float t = clamp01((value - edge0) / (edge1 - edge0));
        return t * t * (3f - 2f * t);
    }

    private static Vec3 screenDirection(ArkFxDraw draw, float angle) {
        return draw.right.scale(Mth.cos(angle)).add(draw.up.scale(Mth.sin(angle)));
    }

    private static Vec3 quadratic(Vec3 a, Vec3 b, Vec3 c, float t) {
        float u = 1f - t;
        return a.scale(u * u).add(b.scale(2f * u * t)).add(c.scale(t * t));
    }

    private static long seedOf(double x, double z, int playerId) {
        long bits = Double.doubleToLongBits(x) * 0x9E3779B97F4A7C15L;
        bits ^= Double.doubleToLongBits(z) * 0xC2B2AE3D27D4EB4FL;
        return bits ^ ((long) playerId * 0x165667B19E3779F9L);
    }

    // ---------------------------------------------------------------------
    // Shared scissor silhouette: twin curved blades with hot cores and an orbiting star court.
    // ---------------------------------------------------------------------

    private static void renderScissor(ArkFxDraw draw, Vec3 center, float angle, float length, float width,
                                      float alpha, boolean charged) {
        if (alpha <= 0.002f) return;
        Col roseDeep = ArkFxDraw.CRIMSON.mix(ArkFxDraw.VIOLET_DEEP, 0.28f);
        Col cyanDeep = ArkFxDraw.AZURE.mix(ArkFxDraw.VIOLET_DEEP, 0.26f);
        drawScissorBlade(draw, center, angle, length, width, roseDeep, ArkFxDraw.ROSE,
                ArkFxDraw.STAR_WHITE.mix(ArkFxDraw.STAR_GOLD, 0.32f), alpha * 0.95f);
        drawScissorBlade(draw, center, angle + (float) Math.PI, length, width, cyanDeep, ArkFxDraw.CYAN,
                ArkFxDraw.ICE, alpha);
        draw.screenGlow(center, width * (charged ? 1.85f : 1.3f), ArkFxDraw.STAR_WHITE.withA(alpha * 0.82f),
                (charged ? ArkFxDraw.STAR_GOLD : ArkFxDraw.ROSE).withA(0f));
        draw.sparkle(center, length * 0.36f, width * 0.4f, -angle * 0.8f + (float) draw.time * 0.04f,
                ArkFxDraw.STAR_WHITE.withA(alpha), ArkFxDraw.STAR_GOLD.withA(alpha * 0.38f));
        if (charged) {
            draw.screenRing(center, length * 1.1f, 0.026f, ArkFxDraw.STAR_GOLD.withA(alpha * 0.34f), 40);
            draw.screenRing(center, length * 0.9f, 0.02f, ArkFxDraw.ROSE.withA(alpha * 0.25f), 36);
        }
        int count = charged ? 6 : 3;
        for (int i = 0; i < count; i++) {
            float orbitAngle = angle * 1.55f + i * TAU / count;
            float radius = length * (0.48f + 0.12f * Mth.sin(orbitAngle * 1.3f + (float) draw.time * 0.13f));
            Vec3 position = center.add(draw.right.scale(Mth.cos(orbitAngle) * radius))
                    .add(draw.up.scale(Mth.sin(orbitAngle) * radius * 0.8f));
            float twinkle = 0.65f + 0.35f * Mth.sin((float) draw.time * 0.42f + i * 1.8f);
            Col colour = i % 3 == 0 ? ArkFxDraw.STAR_GOLD : i % 3 == 1 ? ArkFxDraw.ICE : ArkFxDraw.HOT_PINK;
            float size = length * (charged ? 0.085f : 0.06f) * twinkle;
            draw.sparkle(position, size, size * 0.3f, orbitAngle, ArkFxDraw.STAR_WHITE.mix(colour, 0.45f).withA(alpha),
                    colour.withA(alpha * 0.38f));
        }
    }

    private static void drawScissorBlade(ArkFxDraw draw, Vec3 center, float angle, float length, float width,
                                         Col deep, Col main, Col bright, float alpha) {
        int samples = 18;
        Vec3[] points = new Vec3[samples];
        float[] outer = new float[samples];
        float[] inner = new float[samples];
        float[] core = new float[samples];
        Col[] outerColours = new Col[samples];
        Col[] innerColours = new Col[samples];
        Col[] coreColours = new Col[samples];
        float cs = Mth.cos(angle);
        float sn = Mth.sin(angle);
        Vec3 axis = draw.right.scale(cs).add(draw.up.scale(sn));
        Vec3 perpendicular = draw.up.scale(cs).subtract(draw.right.scale(sn));
        float bend = length * 0.17f;
        for (int i = 0; i < samples; i++) {
            float s = i / (float) (samples - 1);
            points[i] = center.add(axis.scale(s * length)).add(perpendicular.scale(bend * s * s));
            float profile = (float) Math.pow(Math.max(0f, Mth.sin((float) Math.PI * s)), 0.78d) *
                    (0.62f + 0.38f * (1f - s));
            float w = width * profile;
            outer[i] = w * 2.8f;
            inner[i] = w;
            core[i] = w * 0.34f;
            outerColours[i] = main.withA(alpha * 0.16f);
            Col body = deep.mix(main, clamp01(s * 1.8f)).mix(bright, clamp01((s - 0.45f) / 0.55f) * 0.8f);
            innerColours[i] = body.withA(alpha * 0.9f);
            coreColours[i] = bright.mix(ArkFxDraw.WHITE, 0.22f).withA(alpha * 0.92f);
        }
        draw.strip(points, outer, outerColours, 0f, true);
        draw.strip(points, inner, innerColours, 0f, true);
        draw.strip(points, core, coreColours, 0f, true);
    }

    private abstract static class FxEffect {

        final double startTick;

        FxEffect(double startTick) {
            this.startTick = startTick;
        }

        abstract Vec3 focus();

        abstract boolean expired(double now);

        abstract void render(ArkFxDraw draw, float partialTick, float age);

        float shake(float age) {
            return 0f;
        }
    }

    // ---------------------------------------------------------------------
    // Five-part combo: alternating rose crescents and wide cyan orbit cuts.
    // ---------------------------------------------------------------------

    private static final class SlashFx extends FxEffect {

        private final int playerId;
        private final Vec3 origin;
        private final Vec3 aim;
        private final int swing;
        private final boolean empowered;
        private final boolean hit;
        private final long seed;
        private final float duration;
        private final Vec3 focus;

        SlashFx(Fx fx, double now) {
            super(now);
            playerId = fx.playerId();
            origin = fx.position();
            aim = directionOr(fx.direction(), new Vec3(0d, 0d, 1d));
            swing = fx.data() & 3;
            empowered = (fx.data() & 4) != 0;
            hit = (fx.data() & 8) != 0;
            seed = seedOf(origin.x, origin.z, playerId) ^ (swing * 0x517CC1B727220A95L);
            duration = empowered ? 11f : 9f;
            focus = origin.add(aim.scale(1.6d)).add(0d, -0.2d, 0d);
        }

        @Override
        Vec3 focus() {
            return focus;
        }

        @Override
        boolean expired(double now) {
            return now - startTick > duration;
        }

        @Override
        void render(ArkFxDraw draw, float partialTick, float age) {
            if (age < 0f) return;
            float openTicks = empowered ? 2.8f : 3.1f;
            float closeStart = empowered ? 4.2f : 3.6f;
            float head = easeOutCubic(clamp01(age / openTicks));
            float tail = easeInOutCubic(clamp01((age - closeStart) / (duration - 1f - closeStart)));
            float overall = 1f - smooth(duration - 2.3f, duration, age);
            if (head <= tail + 0.003f || overall <= 0f) return;
            float alpha = overall * clamp01(age / 0.55f) * (empowered ? 1.12f : 1f) * (hit ? 1.1f : 1f);
            boolean roseTurn = swing % 2 == 0;
            if (roseTurn) {
                Vec3 center = origin.add(aim.scale(1.18d)).add(0d, -0.2d, 0d);
                Col deep = ArkFxDraw.CRIMSON.mix(ArkFxDraw.VIOLET_DEEP, 0.3f);
                if (empowered) {
                    float sealAlpha = alpha * (1f - 0.45f * smooth(3f, 7f, age));
                    draw.screenRing(center, 1.48f + age * 0.12f, 0.035f,
                            ArkFxDraw.STAR_GOLD.withA(sealAlpha * 0.48f), 40);
                    draw.screenRing(center, 1.26f + age * 0.12f, 0.018f,
                            ArkFxDraw.CYAN.withA(sealAlpha * 0.3f), 36);
                }
                drawCrescent(draw, center, empowered ? 0.255f : 0.205f, alpha, tail, head, deep,
                        ArkFxDraw.ROSE, ArkFxDraw.STAR_WHITE.mix(ArkFxDraw.STAR_GOLD, 0.35f));
                if (empowered) {
                    Vec3 twin = center.add(draw.right.scale(-0.21d)).add(draw.up.scale(0.07d));
                    drawCrescent(draw, twin, 0.18f, alpha * 0.9f, tail, head,
                            ArkFxDraw.AZURE.mix(ArkFxDraw.VIOLET_DEEP, 0.25f), ArkFxDraw.CYAN, ArkFxDraw.ICE);
                }
                drawCrescentDust(draw, center, alpha, tail, head);
            } else {
                Vec3 center = origin.add(aim.scale(1.38d)).add(0d, -0.15d, 0d);
                float radius = empowered ? 2.22f : 2.0f;
                boolean reverse = swing >= 3;
                float startAngle = reverse ? 2.84f : -2.4f;
                float sweep = (reverse ? -1f : 1f) * 5.24f;
                Col deep = ArkFxDraw.AZURE.mix(ArkFxDraw.VIOLET_DEEP, 0.36f);
                drawOrbitSlash(draw, center, radius, 0.79f, startAngle, sweep, empowered ? 0.35f : 0.27f,
                        alpha, tail, head, deep, ArkFxDraw.CYAN, ArkFxDraw.ICE);
                if (empowered) {
                    drawOrbitSlash(draw, center, radius * 0.82f, 0.79f, startAngle, sweep, 0.25f,
                            alpha * 0.92f, tail, head, ArkFxDraw.CRIMSON.mix(ArkFxDraw.VIOLET_DEEP, 0.3f),
                            ArkFxDraw.ROSE, ArkFxDraw.STAR_WHITE.mix(ArkFxDraw.STAR_GOLD, 0.35f));
                }
                drawOrbitDust(draw, center, radius, 0.79f, startAngle, sweep, alpha, tail, head);
                drawOrbitBolts(draw, center, radius, 0.79f, startAngle, sweep, openTicks, alpha, age);
            }
        }

        private void drawCrescent(ArkFxDraw draw, Vec3 center, float maxWidth, float alpha, float tail,
                                  float head, Col deep, Col main, Col bright) {
            int samples = 24;
            Vec3[] points = new Vec3[samples];
            float[] outer = new float[samples];
            float[] inner = new float[samples];
            float[] core = new float[samples];
            Col[] outerColours = new Col[samples];
            Col[] innerColours = new Col[samples];
            Col[] coreColours = new Col[samples];
            Vec3 start = center.add(draw.right.scale(-1.38d)).add(draw.up.scale(-0.96d));
            Vec3 control = center.add(draw.right.scale(0.32d)).add(draw.up.scale(-1.04d));
            Vec3 end = center.add(draw.right.scale(1.38d)).add(draw.up.scale(0.96d));
            for (int i = 0; i < samples; i++) {
                float local = i / (float) (samples - 1);
                float u = Mth.lerp(local, tail, head);
                points[i] = quadratic(start, control, end, u);
                float profile = (float) Math.pow(Math.max(0f, Mth.sin((float) Math.PI * local)), 0.72d);
                float w = maxWidth * profile * (0.58f + 0.42f * local);
                float a = alpha * (0.22f + 0.78f * local);
                outer[i] = w * 2.75f;
                inner[i] = w;
                core[i] = w * 0.36f;
                outerColours[i] = main.withA(a * 0.22f);
                innerColours[i] = deep.mix(main, clamp01(local * 1.45f))
                        .mix(bright, clamp01((local - 0.55f) / 0.45f) * 0.86f).withA(a * 0.9f);
                coreColours[i] = bright.mix(ArkFxDraw.WHITE, 0.35f).withA(a * 0.92f);
            }
            draw.strip(points, outer, outerColours, 0f, true);
            draw.strip(points, inner, innerColours, 0f, true);
            draw.strip(points, core, coreColours, 0f, true);
        }

        private void drawCrescentDust(ArkFxDraw draw, Vec3 center, float alpha, float tail, float head) {
            Vec3 start = center.add(draw.right.scale(-1.38d)).add(draw.up.scale(-0.96d));
            Vec3 control = center.add(draw.right.scale(0.32d)).add(draw.up.scale(-1.04d));
            Vec3 end = center.add(draw.right.scale(1.38d)).add(draw.up.scale(0.96d));
            Col primary = ArkFxDraw.ROSE;
            for (int k = 0; k < 8; k++) {
                float u = head - (k + 1) * 0.082f;
                if (u <= tail || u <= 0.02f) continue;
                Vec3 position = quadratic(start, control, end, u)
                        .add(draw.right.scale((float) ArkFxDraw.noise(seed, k) * 0.3f))
                        .add(draw.up.scale((float) ArkFxDraw.noise(seed, k + 23) * 0.25f));
                float twinkle = 0.55f + 0.45f * Mth.sin((float) draw.time * 0.82f + k * 1.7f);
                float life = clamp01((u - tail) / (head - tail + 0.0001f)) * alpha;
                float size = (0.055f + 0.06f * ArkFxDraw.hash(seed, k + 40)) * (empowered ? 1.3f : 1f) *
                        (0.62f + 0.38f * twinkle);
                Col colour = k % 3 == 0 ? ArkFxDraw.STAR_GOLD : k % 3 == 1 ? ArkFxDraw.ICE : primary;
                draw.sparkle(position, size, size * 0.3f, (float) draw.time * 0.04f + k,
                        ArkFxDraw.STAR_WHITE.mix(colour, 0.5f).withA(life * twinkle),
                        colour.withA(life * 0.35f * twinkle));
            }
        }

        private void drawOrbitSlash(ArkFxDraw draw, Vec3 center, float radius, float squash, float start,
                                    float sweep, float maxWidth, float alpha, float tail, float head,
                                    Col deep, Col main, Col bright) {
            int samples = 44;
            Vec3[] points = new Vec3[samples];
            float[] outer = new float[samples];
            float[] inner = new float[samples];
            float[] core = new float[samples];
            Col[] outerColours = new Col[samples];
            Col[] innerColours = new Col[samples];
            Col[] coreColours = new Col[samples];
            for (int i = 0; i < samples; i++) {
                float local = i / (float) (samples - 1);
                float u = Mth.lerp(local, tail, head);
                float angle = start + sweep * u;
                points[i] = center.add(draw.right.scale(Mth.cos(angle) * radius))
                        .add(draw.up.scale(Mth.sin(angle) * radius * squash));
                float profile = (float) Math.pow(Math.max(0f, Mth.sin((float) Math.PI * local)), 0.62d);
                float w = maxWidth * profile * (0.5f + 0.5f * local);
                float a = alpha * (0.18f + 0.82f * local);
                outer[i] = w * 3f;
                inner[i] = w;
                core[i] = w * 0.3f;
                outerColours[i] = main.withA(a * 0.2f);
                innerColours[i] = deep.mix(main, clamp01(local * 1.6f))
                        .mix(bright, clamp01((local - 0.5f) / 0.5f) * 0.9f).withA(a * 0.92f);
                coreColours[i] = bright.mix(ArkFxDraw.WHITE, 0.3f).withA(a * 0.9f);
            }
            draw.strip(points, outer, outerColours, 0f, true);
            draw.strip(points, inner, innerColours, 0f, true);
            draw.strip(points, core, coreColours, 0f, true);
        }

        private void drawOrbitDust(ArkFxDraw draw, Vec3 center, float radius, float squash, float start,
                                   float sweep, float alpha, float tail, float head) {
            for (int k = 0; k < 9; k++) {
                float u = head - (k + 1) * 0.072f;
                if (u <= tail || u <= 0.02f) continue;
                float angle = start + sweep * u;
                float radial = radius + (float) ArkFxDraw.noise(seed, k + 61) * 0.28f;
                Vec3 position = center.add(draw.right.scale(Mth.cos(angle) * radial))
                        .add(draw.up.scale(Mth.sin(angle) * radial * squash + ArkFxDraw.noise(seed, k + 81) * 0.22f));
                float twinkle = 0.55f + 0.45f * Mth.sin((float) draw.time * 0.78f + k * 1.9f);
                float life = clamp01((u - tail) / (head - tail + 0.0001f)) * alpha;
                float size = (0.06f + 0.065f * ArkFxDraw.hash(seed, k + 101)) * (empowered ? 1.3f : 1f) *
                        (0.62f + 0.38f * twinkle);
                Col colour = k % 3 == 0 ? ArkFxDraw.STAR_GOLD : k % 3 == 1 ? ArkFxDraw.HOT_PINK : ArkFxDraw.ICE;
                draw.sparkle(position, size, size * 0.3f, -angle + k,
                        ArkFxDraw.STAR_WHITE.mix(colour, 0.5f).withA(life * twinkle),
                        colour.withA(life * 0.35f * twinkle));
            }
        }

        private void drawOrbitBolts(ArkFxDraw draw, Vec3 center, float radius, float squash, float start,
                                    float sweep, float openTicks, float alpha, float age) {
            int count = empowered ? 12 : 6;
            for (int k = 0; k < count; k++) {
                float slot = k < 6 ? (k + 0.5f) / 6f : ((k - 6) + 0.25f) / 6f;
                float angle = start + sweep * slot;
                Vec3 base = center.add(draw.right.scale(Mth.cos(angle) * radius))
                        .add(draw.up.scale(Mth.sin(angle) * radius * squash));
                Vec3 radial = base.subtract(center);
                if (radial.lengthSqr() < 1.0E-8) continue;
                radial = radial.normalize();
                float life = age - openTicks * slot;
                if (life <= 0f || life > 7.5f) continue;
                float progress = clamp01(life / 7.5f);
                float travel = (empowered ? 1.45f : 1.0f) * easeOutCubic(progress);
                Vec3 position = base.add(radial.scale(travel));
                Col colour = k % 4 == 0 ? ArkFxDraw.STAR_GOLD :
                        k % 4 == 1 ? ArkFxDraw.ICE : k % 4 == 2 ? ArkFxDraw.HOT_PINK : ArkFxDraw.CYAN;
                float a = alpha * (1f - progress) * (1f - progress);
                float size = (empowered ? 0.17f : 0.125f) * (0.55f + 0.45f * (1f - progress));
                Vec3 tail = position.subtract(radial.scale(size * 3.0f));
                draw.beam(tail, position, 0.004f, size * 0.44f, colour.withA(0f), colour.withA(a * 0.85f), true);
                draw.sparkle(position, size, size * 0.3f, age * 0.17f + k, colour.mix(ArkFxDraw.WHITE, 0.35f).withA(a),
                        colour.withA(a * 0.32f));
            }
        }
    }

    // ---------------------------------------------------------------------
    // Thrown scissor: a spinning twin-blade sigil with a comet tail and constellation tether.
    // ---------------------------------------------------------------------

    private static final class BladeFx extends FxEffect {

        private final int playerId;
        private final boolean empowered;
        private final long seed;
        private final List<Vec3> trail = new ArrayList<>();
        private Vec3 previous;
        private Vec3 position;
        private Vec3 aim;

        BladeFx(Fx fx, double now) {
            super(now);
            playerId = fx.playerId();
            empowered = (fx.data() & 1) != 0;
            position = fx.position();
            previous = position;
            aim = directionOr(fx.direction(), new Vec3(0d, 0d, 1d));
            seed = seedOf(position.x, position.z, playerId);
            trail.add(position);
        }

        void update(Vec3 next, Vec3 look) {
            previous = position;
            position = next;
            aim = directionOr(look, aim);
            if (trail.isEmpty() || trail.get(trail.size() - 1).distanceToSqr(previous) > 1.0E-8) {
                trail.add(previous);
            }
            while (trail.size() > 18) trail.remove(0);
        }

        @Override
        Vec3 focus() {
            return position;
        }

        @Override
        boolean expired(double now) {
            return now - startTick > 38d;
        }

        @Override
        void render(ArkFxDraw draw, float partialTick, float age) {
            if (age < 0f) return;
            float alpha = 1f - smooth(34f, 38f, age);
            if (alpha <= 0.002f) return;
            Vec3 point = previous.lerp(position, partialTick);
            renderTrail(draw, point, alpha);
            float pulse = 0.9f + 0.1f * Mth.sin((float) draw.time * 0.47f + (float) (seed % 31L));
            float spin = age * (empowered ? 0.63f : 0.55f) + 0.2f;
            renderScissor(draw, point, spin, (empowered ? 1.32f : 1.04f) * pulse,
                    (empowered ? 0.235f : 0.175f) * pulse, alpha, empowered);
            renderConstellation(draw, point, partialTick, alpha);
            if (age < 5f) {
                float f = 1f - age / 5f;
                draw.screenGlow(point, (empowered ? 0.68f : 0.5f) * (0.8f + 0.4f * (1f - f)),
                        ArkFxDraw.STAR_WHITE.withA(alpha * f * 0.6f), ArkFxDraw.ROSE.withA(0f));
            }
        }

        private void renderTrail(ArkFxDraw draw, Vec3 head, float alpha) {
            List<Vec3> samples = new ArrayList<>(trail);
            if (samples.isEmpty() || samples.get(samples.size() - 1).distanceToSqr(head) > 1.0E-8) {
                samples.add(head);
            } else {
                samples.set(samples.size() - 1, head);
            }
            int count = samples.size();
            if (count < 2) return;
            Vec3[] points = samples.toArray(new Vec3[0]);
            float[] outer = new float[count];
            float[] rose = new float[count];
            float[] cyan = new float[count];
            Col[] outerColours = new Col[count];
            Col[] roseColours = new Col[count];
            Col[] cyanColours = new Col[count];
            for (int i = 0; i < count; i++) {
                float f = i / (float) (count - 1);
                float w = f * (0.055f + (empowered ? 0.21f : 0.15f) * f);
                float a = alpha * f;
                outer[i] = w * 3.4f;
                rose[i] = w * 0.9f;
                cyan[i] = w * 0.72f;
                outerColours[i] = ArkFxDraw.VIOLET
                        .mix(ArkFxDraw.ROSE, 0.45f + 0.3f * Mth.sin(i * 0.6f + (float) draw.time * 0.18f))
                        .withA(a * 0.15f);
                roseColours[i] = ArkFxDraw.CRIMSON.mix(ArkFxDraw.HOT_PINK, f)
                        .mix(ArkFxDraw.STAR_GOLD, f * f * 0.42f).withA(a * 0.76f);
                cyanColours[i] = ArkFxDraw.AZURE.mix(ArkFxDraw.CYAN, f).mix(ArkFxDraw.ICE, f * f * 0.55f)
                        .withA(a * 0.86f);
            }
            draw.strip(points, outer, outerColours, 0f, true);
            draw.strip(points, rose, roseColours, 0.045f, true);
            draw.strip(points, cyan, cyanColours, -0.045f, true);
        }

        private void renderConstellation(ArkFxDraw draw, Vec3 head, float partialTick, float alpha) {
            Minecraft minecraft = Minecraft.getInstance();
            ClientLevel level = minecraft.level;
            if (level == null) return;
            Entity entity = level.getEntity(playerId);
            if (!(entity instanceof Player owner)) return;
            Vec3 eye = owner.getEyePosition(partialTick);
            Vec3 view = owner.getViewVector(partialTick);
            if (view.lengthSqr() < 1.0E-8) return;
            view = view.normalize();
            Vec3 side = view.cross(new Vec3(0d, 1d, 0d));
            if (side.lengthSqr() < 1.0E-6) side = draw.right;
            side = side.normalize();
            Vec3 anchor = eye.add(view.scale(0.42d)).add(side.scale(0.36d)).add(0d, -0.3d, 0d);
            Vec3 span = head.subtract(anchor);
            double distance = span.length();
            if (distance < 0.08d || distance > 20d) return;
            float sway = Mth.sin((float) draw.time * 0.12f + (float) (seed % 17L)) * 0.06f;
            Vec3 control = anchor.add(head).scale(0.5d).add(0d, -Math.min(0.25d, distance * 0.06d), 0d)
                    .add(draw.right.scale(sway));
            final int nodes = 9;
            Vec3[] points = new Vec3[nodes];
            for (int i = 0; i < nodes; i++) {
                points[i] = quadratic(anchor, control, head, i / (float) (nodes - 1));
            }
            for (int i = 0; i < nodes - 1; i++) {
                Col colour = (i % 2 == 0 ? ArkFxDraw.STAR_GOLD : ArkFxDraw.CYAN);
                draw.beam(points[i], points[i + 1], 0.034f, 0.034f, colour.withA(alpha * 0.09f),
                        colour.withA(alpha * 0.09f), true);
                draw.beam(points[i], points[i + 1], 0.013f, 0.013f,
                        colour.mix(ArkFxDraw.WHITE, 0.45f).withA(alpha * 0.46f),
                        colour.mix(ArkFxDraw.WHITE, 0.45f).withA(alpha * 0.46f), true);
                if (i % 2 == 0 && i + 2 < nodes) {
                    draw.beam(points[i], points[i + 2], 0.011f, 0.011f, ArkFxDraw.ICE.withA(alpha * 0.12f),
                            ArkFxDraw.ICE.withA(alpha * 0.12f), true);
                }
            }
            float phase = (float) (seed & 1023L) / 1024f * TAU;
            for (int i = 0; i < nodes; i++) {
                float twinkle = 0.6f + 0.4f * Mth.sin((float) draw.time * 0.48f + i * 1.8f + phase);
                float size = (i == 0 ? 0.09f :
                        i == nodes - 1 ? 0.135f : 0.07f + 0.035f * ArkFxDraw.hash(seed, i + 300)) *
                        (empowered ? 1.18f : 1f);
                Col colour = i % 3 == 0 ? ArkFxDraw.STAR_GOLD : i % 3 == 1 ? ArkFxDraw.ICE : ArkFxDraw.HOT_PINK;
                draw.sparkle(points[i], size, size * 0.3f, (float) draw.time * 0.04f + i,
                        ArkFxDraw.STAR_WHITE.mix(colour, 0.45f).withA(alpha * (0.55f + 0.45f * twinkle)),
                        colour.withA(alpha * 0.38f * twinkle));
            }
        }
    }

    // ---------------------------------------------------------------------
    // Snap: the scissors shut and detonate into a supernova of stars and shock rings.
    // ---------------------------------------------------------------------

    private static final class SnapFx extends FxEffect {

        private final Vec3 center;
        private final boolean empowered;
        private final long seed;

        SnapFx(Fx fx, double now) {
            super(now);
            center = fx.position();
            empowered = (fx.data() & 1) != 0;
            seed = seedOf(center.x, center.z, fx.playerId());
        }

        @Override
        Vec3 focus() {
            return center;
        }

        @Override
        boolean expired(double now) {
            return now - startTick > 16d;
        }

        @Override
        float shake(float age) {
            if (age < 0f || age >= 8f) return 0f;
            float fade = 1f - age / 8f;
            return (empowered ? 1.18f : 0.9f) * fade * fade;
        }

        @Override
        void render(ArkFxDraw draw, float partialTick, float age) {
            if (age < 0f || age > 16f) return;
            float p = clamp01(age / 16f);
            float fade = (1f - p) * (1f - p);
            float flash = 1f - smooth(0f, 0.18f, p);
            float out = easeOutQuint(p);
            float proximity = Mth.clamp((float) Math.sqrt(center.distanceToSqr(draw.camera)) / 4.2f, 0.42f, 1f);
            float scale = (empowered ? 1.2f : 1f) * proximity;
            float coreRadius = (0.55f + 2.4f * out) * scale;
            draw.glow(center, coreRadius * 1.55f, coreRadius * 1.32f,
                    ArkFxDraw.CYAN.withA(clamp01(flash * 0.3f + fade * 0.28f)),
                    ArkFxDraw.VIOLET_DEEP.withA(0f), 36);
            draw.glow(center, coreRadius * 1.22f, coreRadius * 1.04f, ArkFxDraw.STAR_WHITE.mix(ArkFxDraw.HOT_PINK, 0.5f)
                    .withA(clamp01(flash * 0.9f + fade * 0.52f)), ArkFxDraw.VIOLET_DEEP.withA(0f), 40);
            draw.screenGlow(center, coreRadius * 0.62f,
                    ArkFxDraw.STAR_WHITE.withA(clamp01(flash * 1.25f + fade * 0.4f)),
                    ArkFxDraw.ROSE.withA(0f));
            float ring = easeOutCubic(clamp01(age / 12f));
            float r1 = (0.35f + 4.1f * ring) * scale;
            draw.screenRing(center, r1, 0.14f * (1f - p) + 0.02f, ArkFxDraw.STAR_GOLD.withA(fade * 0.9f), 48);
            draw.screenRing(center, r1 * 0.72f, 0.095f * (1f - p) + 0.015f, ArkFxDraw.HOT_PINK.withA(fade * 0.8f), 42);
            draw.screenRing(center, r1 * 1.22f, 0.055f * (1f - p) + 0.012f, ArkFxDraw.CYAN.withA(fade * 0.58f), 48);
            draw.ring(center.add(0d, -0.32d, 0d), new Vec3(1d, 0d, 0d), new Vec3(0d, 0d, 1d),
                    (0.45f + 4.6f * ring) * scale, (0.075f * (1f - p) + 0.015f) * Math.max(0.7f, proximity),
                    ArkFxDraw.VIOLET.mix(ArkFxDraw.CYAN, 0.45f).withA(fade * 0.42f), 48);
            draw.sparkle(center, (2.05f + 1.25f * out) * scale, (0.19f + 0.11f * fade) * scale, 0.35f + p * 1.1f,
                    ArkFxDraw.STAR_WHITE.withA(clamp01(flash * 0.95f + fade * 0.32f)),
                    ArkFxDraw.STAR_GOLD.withA(fade * 0.55f));
            draw.sparkle(center, (1.35f + 0.9f * out) * scale, (0.13f + 0.08f * fade) * scale,
                    0.35f + p * 1.1f + 0.785f,
                    ArkFxDraw.HOT_PINK.mix(ArkFxDraw.WHITE, 0.55f).withA(fade * 0.82f),
                    ArkFxDraw.CYAN.withA(fade * 0.42f));
            int rays = empowered ? 18 : 12;
            for (int k = 0; k < rays; k++) {
                float angle = k * TAU / rays + (float) ArkFxDraw.noise(seed, k) * 0.18f + p * 0.25f;
                Vec3 direction = screenDirection(draw, angle);
                float speed = (0.65f + 0.35f * ArkFxDraw.hash(seed, k + 50)) * scale;
                float inner = 0.25f + (empowered ? 1.45f : 1.1f) * speed * out;
                float outer = inner + (empowered ? 2.9f : 2.15f) * speed * (1f - p * 0.55f);
                float halfWidth = (empowered ? 0.08f : 0.06f) * speed * (1f - p) * (1f - p) + 0.01f;
                Col colour = k % 3 == 0 ? ArkFxDraw.HOT_PINK : k % 3 == 1 ? ArkFxDraw.CYAN : ArkFxDraw.STAR_GOLD;
                draw.ray(center, direction, inner, outer, halfWidth,
                        ArkFxDraw.STAR_WHITE.mix(colour, 0.55f).withA(fade * 0.95f),
                        colour.withA(0f));
            }
            int stars = empowered ? 22 : 16;
            float travel = easeOutCubic(clamp01(age / 14f));
            for (int k = 0; k < stars; k++) {
                float angle = k * GOLDEN_ANGLE + (float) ArkFxDraw.noise(seed, k + 100) * 0.42f;
                float speed = 0.55f + 0.85f * ArkFxDraw.hash(seed, k + 130);
                float distance = travel * (2.5f + 2.8f * speed) * scale;
                Vec3 position = center.add(draw.right.scale(Mth.cos(angle) * distance))
                        .add(draw.up.scale(Mth.sin(angle) * distance));
                float a = clamp01(fade * (0.5f + 0.5f * ArkFxDraw.hash(seed, k + 160)));
                Col colour = k % 4 == 0 ? ArkFxDraw.CYAN :
                        k % 4 == 1 ? ArkFxDraw.STAR_GOLD : k % 4 == 2 ? ArkFxDraw.HOT_PINK : ArkFxDraw.STAR_WHITE;
                float size = (0.075f + 0.115f * ArkFxDraw.hash(seed, k + 190)) * (1f - p * 0.4f) * scale;
                draw.sparkle(position, size, size * 0.28f, angle + age * 0.15f, colour.withA(a),
                        colour.withA(a * 0.38f));
            }
        }
    }

    // ---------------------------------------------------------------------
    // Right-click guard: two cyan blades snip shut inside a clockwork parry seal.
    // ---------------------------------------------------------------------

    private static final class ParryFx extends FxEffect {

        private final int playerId;
        private final Vec3 origin;
        private final Vec3 aim;
        private final Vec3 focus;

        ParryFx(Fx fx, double now) {
            super(now);
            playerId = fx.playerId();
            origin = fx.position();
            aim = directionOr(fx.direction(), new Vec3(0d, 0d, 1d));
            focus = origin.add(aim.scale(1.35d)).add(0d, -0.06d, 0d);
        }

        @Override
        Vec3 focus() {
            return focus;
        }

        @Override
        boolean expired(double now) {
            return now - startTick > 10d;
        }

        @Override
        void render(ArkFxDraw draw, float partialTick, float age) {
            if (age < 0f || age > 10f) return;
            Minecraft minecraft = Minecraft.getInstance();
            Vec3 eye = origin;
            Vec3 look = aim;
            if (minecraft.level != null && minecraft.level.getEntity(playerId) instanceof Player owner) {
                eye = owner.getEyePosition(partialTick);
                look = directionOr(owner.getViewVector(partialTick), aim);
            }
            Vec3 center = eye.add(look.scale(1.35d)).add(0d, -0.06d, 0d);
            float appear = clamp01(age / 0.45f);
            float fade = 1f - smooth(6.8f, 10f, age);
            float alpha = appear * fade;
            float closing = 1f - easeOutCubic(clamp01(age / 2.1f));
            float opening = 0.035f + 0.64f * closing;
            Vec3 pivot = center.add(draw.right.scale(-0.72d));
            float length = 1.92f + 0.12f * closing;
            float width = 0.185f + 0.035f * closing;
            drawSnipBlade(draw, pivot, opening, length, width, ArkFxDraw.AZURE.mix(ArkFxDraw.VIOLET_DEEP, 0.18f),
                    ArkFxDraw.CYAN, ArkFxDraw.ICE, alpha, -1f);
            drawSnipBlade(draw, pivot, -opening, length, width * 0.94f, ArkFxDraw.AZURE,
                    ArkFxDraw.CYAN.mix(ArkFxDraw.ICE, 0.25f),
                    ArkFxDraw.WHITE, alpha, 1f);
            float guard = appear * fade;
            float ringRadius = 0.86f + 0.05f * Mth.sin(age * 0.8f);
            draw.screenRing(center, ringRadius, 0.03f, ArkFxDraw.CYAN.withA(guard * 0.55f), 40);
            draw.screenRing(center, 1.03f, 0.017f, ArkFxDraw.STAR_GOLD.withA(guard * 0.3f), 40);
            for (int k = 0; k < 8; k++) {
                float angle = k * TAU / 8f + age * 0.06f;
                Vec3 position = center.add(screenDirection(draw, angle).scale(1.03d));
                float twinkle = 0.55f + 0.45f * Mth.sin((float) draw.time * 0.5f + k * 1.7f);
                Col colour = k % 2 == 0 ? ArkFxDraw.ICE : ArkFxDraw.STAR_GOLD;
                draw.sparkle(position, 0.065f + 0.025f * twinkle, 0.021f, age * 0.1f + k,
                        ArkFxDraw.STAR_WHITE.mix(colour, 0.4f).withA(guard * 0.72f * twinkle),
                        colour.withA(guard * 0.3f * twinkle));
            }
            float flash = 1f - clamp01(Math.abs(age - 2.05f) / 2.2f);
            if (flash > 0.02f) {
                Vec3 flare = center.add(draw.right.scale(0.48d));
                draw.screenGlow(flare, 0.42f + 0.52f * (1f - flash), ArkFxDraw.ICE.withA(flash * fade * 0.86f),
                        ArkFxDraw.CYAN.withA(0f));
                draw.sparkle(flare, 0.5f * flash, 0.085f * flash, 0.5f, ArkFxDraw.WHITE.withA(flash * fade),
                        ArkFxDraw.CYAN.withA(flash * fade * 0.48f));
            }
        }

        private static void drawSnipBlade(ArkFxDraw draw, Vec3 pivot, float angle, float length, float width,
                                          Col deep, Col main, Col bright, float alpha, float bendSign) {
            int samples = 20;
            Vec3[] points = new Vec3[samples];
            float[] outer = new float[samples];
            float[] inner = new float[samples];
            float[] core = new float[samples];
            Col[] outerColours = new Col[samples];
            Col[] innerColours = new Col[samples];
            Col[] coreColours = new Col[samples];
            float cs = Mth.cos(angle);
            float sn = Mth.sin(angle);
            Vec3 axis = draw.right.scale(cs).add(draw.up.scale(sn));
            Vec3 perpendicular = draw.up.scale(cs).subtract(draw.right.scale(sn));
            float bend = bendSign * width * 1.65f;
            for (int i = 0; i < samples; i++) {
                float s = i / (float) (samples - 1);
                points[i] = pivot.add(axis.scale(s * length))
                        .add(perpendicular.scale(bend * s * Mth.sin((float) Math.PI * s)));
                float profile = (float) Math.pow(Math.max(0f, Mth.sin((float) Math.PI * s)), 0.76d) *
                        (0.66f + 0.34f * (1f - s));
                float w = width * profile;
                outer[i] = w * 2.7f;
                inner[i] = w;
                core[i] = w * 0.34f;
                outerColours[i] = main.withA(alpha * 0.17f);
                innerColours[i] = deep.mix(main, clamp01(s * 1.9f)).mix(bright, clamp01((s - 0.5f) / 0.5f) * 0.86f)
                        .withA(alpha * 0.9f);
                coreColours[i] = bright.mix(ArkFxDraw.WHITE, 0.22f).withA(alpha * 0.92f);
            }
            draw.strip(points, outer, outerColours, 0f, true);
            draw.strip(points, inner, innerColours, 0f, true);
            draw.strip(points, core, coreColours, 0f, true);
        }
    }

    // Successful parry: a golden-cyan resonance seal and an outward spray of star sparks.
    private static final class ParrySuccessFx extends FxEffect {

        private final int playerId;
        private final Vec3 center;
        private final boolean foe;
        private final long seed;

        ParrySuccessFx(Fx fx, double now) {
            super(now);
            playerId = fx.playerId();
            center = fx.position();
            foe = (fx.data() & 1) != 0;
            seed = seedOf(center.x, center.z, playerId) ^ 0x6A09E667F3BCC909L;
        }

        @Override
        Vec3 focus() {
            return center;
        }

        @Override
        boolean expired(double now) {
            return now - startTick > 14d;
        }

        @Override
        float shake(float age) {
            if (age < 0f || age >= 5f) return 0f;
            float fade = 1f - age / 5f;
            return (foe ? 0.3f : 0.18f) * fade * fade;
        }

        @Override
        void render(ArkFxDraw draw, float partialTick, float age) {
            if (age < 0f || age > 14f) return;
            Minecraft minecraft = Minecraft.getInstance();
            boolean self = minecraft.player != null && minecraft.player.getId() == playerId;
            boolean firstPerson = self && minecraft.player != null &&
                    draw.camera.distanceToSqr(minecraft.player.getEyePosition(partialTick)) < 0.09d;
            Vec3 point = firstPerson ? draw.camera.add(draw.look.scale(1.15d)) : center;
            float gain = firstPerson ? 0.62f : 1f;
            float p = clamp01(age / 14f);
            float fade = (1f - p) * (1f - p);
            float flash = 1f - smooth(0f, 0.22f, p);
            float out = easeOutCubic(clamp01(age / 11f));
            float a = fade * gain;
            float core = 0.48f + 1.55f * out;
            draw.screenGlow(point, core * 1.15f,
                    (foe ? ArkFxDraw.STAR_WHITE.mix(ArkFxDraw.STAR_GOLD, 0.35f) :
                            ArkFxDraw.STAR_WHITE.mix(ArkFxDraw.ICE, 0.3f))
                            .withA(clamp01(a * (0.55f + flash * 0.5f))),
                    ArkFxDraw.CYAN.withA(0f));
            draw.screenGlow(point, core * 0.64f, ArkFxDraw.WHITE.withA(clamp01(a * (0.6f + flash * 0.55f))),
                    ArkFxDraw.STAR_GOLD.withA(0f));
            float goldRing = 0.45f + 2.35f * out;
            float cyanRing = 0.3f + 1.8f * out;
            draw.screenRing(point, goldRing, 0.11f * (1f - p) + 0.02f, ArkFxDraw.STAR_GOLD.withA(a * 0.86f), 46);
            draw.screenRing(point, cyanRing, 0.06f * (1f - p) + 0.015f, ArkFxDraw.CYAN.withA(a * 0.78f), 42);
            draw.screenRing(point, cyanRing * 0.74f, 0.03f * (1f - p) + 0.012f, ArkFxDraw.ICE.withA(a * 0.58f), 36);
            draw.sparkle(point, (0.5f * (1f - p) + 0.09f) * (foe ? 1.15f : 1f),
                    (0.1f * (1f - p) + 0.025f) * (foe ? 1.12f : 1f),
                    age * 0.09f, ArkFxDraw.STAR_WHITE.withA(a * 1.1f),
                    (foe ? ArkFxDraw.STAR_GOLD : ArkFxDraw.CYAN).withA(a * 0.48f));
            for (int k = 0; k < 12; k++) {
                float angle = k * TAU / 12f + age * 0.05f;
                Vec3 direction = screenDirection(draw, angle);
                float inner = goldRing * (0.82f + 0.04f * Mth.sin(k * 1.7f));
                float outer = inner + (0.32f + 0.12f * ArkFxDraw.hash(seed, k + 20)) * (1f - p) + 0.04f;
                Col colour = k % 3 == 0 ? ArkFxDraw.CYAN : k % 3 == 1 ? ArkFxDraw.STAR_GOLD : ArkFxDraw.ICE;
                draw.ray(point, direction, inner, outer, 0.055f * (1f - p) + 0.012f,
                        colour.mix(ArkFxDraw.WHITE, 0.55f).withA(a * 0.88f), colour.withA(0f));
            }
            int stars = foe ? 22 : 18;
            for (int k = 0; k < stars; k++) {
                float angle = k * GOLDEN_ANGLE + (float) ArkFxDraw.noise(seed, k + 70) * 0.35f;
                float speed = 0.55f + 0.65f * ArkFxDraw.hash(seed, k + 90);
                float distance = 0.35f + (2.35f + 1.0f * speed) * out;
                Vec3 position = point.add(draw.right.scale(Mth.cos(angle) * distance))
                        .add(draw.up.scale(Mth.sin(angle) * distance));
                float twinkle = 0.6f + 0.4f * Mth.sin((float) draw.time * 0.55f + k * 1.9f);
                float starAlpha = a * twinkle * (0.5f + 0.5f * ArkFxDraw.hash(seed, k + 110));
                Col colour = k % 4 == 0 ? ArkFxDraw.CYAN :
                        k % 4 == 1 ? ArkFxDraw.STAR_GOLD : k % 4 == 2 ? ArkFxDraw.ICE : ArkFxDraw.HOT_PINK;
                float size = (0.055f + 0.085f * ArkFxDraw.hash(seed, k + 130)) * (1f - p * 0.35f);
                draw.sparkle(position, size, size * 0.3f, angle + age * 0.12f,
                        ArkFxDraw.STAR_WHITE.mix(colour, 0.45f).withA(starAlpha),
                        colour.withA(starAlpha * 0.36f));
            }
        }
    }

    // Projectile parry: a compact cyan-gold burst at the point of interception.
    private static final class ImpactFx extends FxEffect {

        private final Vec3 center;
        private final long seed;

        ImpactFx(Fx fx, double now) {
            super(now);
            center = fx.position();
            seed = seedOf(center.x, center.z, fx.playerId()) ^ 0xBB67AE8584CAA73BL;
        }

        @Override
        Vec3 focus() {
            return center;
        }

        @Override
        boolean expired(double now) {
            return now - startTick > 9d;
        }

        @Override
        void render(ArkFxDraw draw, float partialTick, float age) {
            if (age < 0f || age > 9f) return;
            float p = clamp01(age / 9f);
            float fade = (1f - p) * (1f - p);
            float out = easeOutCubic(clamp01(age / 8f));
            draw.screenGlow(center, 0.16f + 0.68f * out, ArkFxDraw.STAR_WHITE.mix(ArkFxDraw.CYAN, 0.45f).withA(fade),
                    ArkFxDraw.CYAN.withA(0f));
            draw.screenRing(center, 0.18f + 0.98f * out, 0.075f * (1f - p) + 0.012f, ArkFxDraw.CYAN.withA(fade * 0.9f),
                    32);
            draw.screenRing(center, 0.12f + 0.66f * out, 0.04f * (1f - p) + 0.01f,
                    ArkFxDraw.STAR_GOLD.withA(fade * 0.78f), 28);
            for (int k = 0; k < 8; k++) {
                float angle = k * TAU / 8f + (float) ArkFxDraw.noise(seed, k) * 0.28f + age * 0.12f;
                Vec3 direction = screenDirection(draw, angle);
                float inner = 0.1f + 0.45f * out;
                float outer = inner + 0.46f * (1f - p) + 0.1f;
                Col colour = k % 3 == 0 ? ArkFxDraw.STAR_GOLD : k % 3 == 1 ? ArkFxDraw.ICE : ArkFxDraw.CYAN;
                draw.ray(center, direction, inner, outer, 0.043f * (1f - p) + 0.01f,
                        colour.mix(ArkFxDraw.WHITE, 0.45f).withA(fade * 0.95f), colour.withA(0f));
            }
            for (int k = 0; k < 8; k++) {
                float angle = k * GOLDEN_ANGLE + (float) ArkFxDraw.noise(seed, k + 40) * 0.3f;
                float distance = 0.12f + (0.55f + 0.65f * ArkFxDraw.hash(seed, k + 55)) * out;
                Vec3 position = center.add(draw.right.scale(Mth.cos(angle) * distance))
                        .add(draw.up.scale(Mth.sin(angle) * distance));
                float size = (0.045f + 0.06f * ArkFxDraw.hash(seed, k + 65)) * (1f - p * 0.4f);
                Col colour = k % 2 == 0 ? ArkFxDraw.STAR_GOLD : ArkFxDraw.ICE;
                draw.sparkle(position, size, size * 0.3f, angle + age * 0.2f,
                        colour.mix(ArkFxDraw.WHITE, 0.35f).withA(fade), colour.withA(fade * 0.38f));
            }
        }
    }

    // ---------------------------------------------------------------------
    // Big Rip: a ghost scissor flies out, snaps into a torn seam of spacetime, then is stitched shut.
    // ---------------------------------------------------------------------

    private static final class RiftFx extends FxEffect {

        private final int playerId;
        private final Vec3 start;
        private final Vec3 end;
        private final Vec3 axis;
        private final Vec3 hero;
        private final float length;
        private final float reach;
        private final int charges;
        private final long seed;

        RiftFx(Fx fx, double now) {
            super(now);
            playerId = fx.playerId();
            start = fx.position();
            axis = fx.direction();
            length = (float) axis.length();
            end = start.add(axis);
            charges = fx.data() & 0xFF;
            reach = Mth.clamp(length / 8f, 0.25f, 1f);
            seed = seedOf(start.x, start.z, playerId) ^ ((long) charges * 0x3C6EF372FE94F82BL);
            float factor = length > 1.0E-4f ? Math.min(0.56f, 4.2f / length) : 0f;
            hero = start.add(axis.scale(factor));
        }

        @Override
        Vec3 focus() {
            return hero;
        }

        @Override
        boolean expired(double now) {
            return now - startTick > 36.5d;
        }

        @Override
        float shake(float age) {
            if (age < 0f || age >= 4.5f) return 0f;
            float fade = 1f - age / 4.5f;
            return (0.22f + charges * 0.012f) * fade * fade;
        }

        @Override
        void render(ArkFxDraw draw, float partialTick, float age) {
            if (age < 0f || age > 36.5f || length < 0.05f) return;
            float tm = (float) draw.time;
            float open = easeOutCubic(clamp01(age / 4.5f));
            float close = smooth(25f, 35f, age);
            float widthScale = open * (1f - close);
            float fade = clamp01((age + 0.4f) / 1.2f) * (1f - smooth(34.5f, 36.5f, age));
            if (fade <= 0.002f) return;
            float chargeLevel = charges / 16f;
            float widthBase = (0.24f + 0.036f * charges) * widthScale * reach;
            float phase = (float) (seed & 0xFFFFL) / 65536f * TAU;
            renderWake(draw, fade, widthScale, phase);
            if (age < 4.6f) {
                float ghost = 1f - clamp01(age / 4.6f);
                float reachScale = 0.6f + 0.4f * reach;
                renderScissor(draw, hero, age * 1.25f + 0.4f,
                        (1.05f + charges * 0.025f) * (0.8f + 0.2f * open) * reachScale,
                        (0.17f + charges * 0.007f) * reachScale, ghost * ghost * fade, true);
            }
            if (age < 5f) {
                float f = 1f - age / 5f;
                float reachScale = 0.6f + 0.4f * reach;
                draw.screenGlow(hero, (0.38f + charges * 0.045f) * (1f + f * 0.8f) * reachScale,
                        ArkFxDraw.STAR_WHITE.withA(clamp01(f * f * 1.2f)), ArkFxDraw.HOT_PINK.withA(0f));
                draw.sparkle(hero, (0.45f + charges * 0.04f) * f * reachScale, 0.09f * f * reachScale, age * 0.85f,
                        ArkFxDraw.STAR_WHITE.withA(clamp01(f * 1.1f)), ArkFxDraw.ROSE.withA(f * 0.45f));
            }
            float axR = (float) axis.dot(draw.right);
            float axU = (float) axis.dot(draw.up);
            float projected = (float) Math.sqrt(axR * axR + axU * axU);
            Vec3 heroDir;
            if (projected < length * 0.28f || projected < 0.25f) {
                // When aiming straight down the sight line, reveal the gash across the view instead of end-on.
                float tilt = -0.10f + (float) ArkFxDraw.noise(seed, 3) * 0.05f;
                heroDir = draw.right.scale(Mth.cos(tilt)).add(draw.up.scale(Mth.sin(tilt)));
            } else {
                heroDir = draw.right.scale(axR / projected).add(draw.up.scale(axU / projected));
            }
            heroDir = heroDir.normalize();
            Vec3 heroPerp = heroDir.cross(draw.look);
            if (heroPerp.lengthSqr() < 1.0E-6) heroPerp = draw.up;
            heroPerp = heroPerp.normalize();
            float visualLength = Mth.clamp(length * 0.72f, 0.6f, 8.4f);
            float halfLength = visualLength * 0.5f * (0.32f + 0.68f * open);
            int samples = 45;
            Vec3[] points = new Vec3[samples];
            float[] outer = new float[samples];
            float[] middle = new float[samples];
            float[] main = new float[samples];
            float[] core = new float[samples];
            Col[] outerColours = new Col[samples];
            Col[] middleColours = new Col[samples];
            Col[] mainColours = new Col[samples];
            Col[] coreColours = new Col[samples];
            for (int i = 0; i < samples; i++) {
                float s = -1f + 2f * i / (samples - 1f);
                float env = (float) Math.pow(Math.max(0f, 1f - (float) Math.pow(Math.abs(s), 1.55d)), 0.78d);
                float wave = 0.16f * Mth.sin(s * 10.5f + tm * 0.55f + phase) +
                        0.09f * Mth.sin(s * 23f - tm * 0.9f + phase * 1.7f);
                float w = widthBase * env * Math.max(0.05f, 1f + wave);
                float sway = widthBase * 0.15f * Mth.sin(s * 7.3f + tm * 0.35f + phase) * (1f - s * s);
                points[i] = hero.add(heroDir.scale(s * halfLength)).add(heroPerp.scale(sway));
                outer[i] = w * 3.1f;
                middle[i] = w * 1.65f;
                main[i] = w;
                core[i] = w * 0.34f;
                outerColours[i] = ArkFxDraw.VIOLET_DEEP
                        .mix(ArkFxDraw.VIOLET, 0.5f + 0.3f * Mth.sin(s * 8f + tm * 0.4f + phase))
                        .withA(fade * 0.26f);
                middleColours[i] = ArkFxDraw.CRIMSON
                        .mix(ArkFxDraw.HOT_PINK, 0.45f + 0.35f * Mth.cos(s * 12f - tm * 0.6f + phase))
                        .withA(fade * 0.55f);
                mainColours[i] = ArkFxDraw.HOT_PINK.mix(ArkFxDraw.ROSE, clamp01(1f - Math.abs(s)) * 0.7f)
                        .withA(fade * 0.9f);
                coreColours[i] = ArkFxDraw.STAR_WHITE.mix(ArkFxDraw.ICE, 0.25f)
                        .mix(ArkFxDraw.HOT_PINK, clamp01(Math.abs(s) * 1.15f) * 0.7f).withA(fade * 0.95f);
            }
            draw.strip(points, outer, outerColours, 0f, true);
            draw.strip(points, middle, middleColours, 0f, true);
            draw.strip(points, main, mainColours, 0f, true);
            draw.strip(points, core, coreColours, 0f, true);
            renderArkHalo(draw, fade, open * (1f - close), halfLength, phase, chargeLevel);
            renderCracks(draw, fade, widthBase, open * (1f - close) * reach, halfLength, heroDir, heroPerp, phase);
            renderStitches(draw, age, fade, widthBase, halfLength, heroDir, heroPerp, phase);
            renderRiftStars(draw, fade, widthBase, halfLength, heroDir, heroPerp, phase, chargeLevel);
        }

        /** 鸿蒙星环绕裂隙反向运转，充能越高，星轨越明亮、越宽。 */
        private void renderArkHalo(ArkFxDraw draw, float fade, float open, float halfLength, float phase,
                                   float chargeLevel) {
            if (open <= 0.01f) return;
            float tm = (float) draw.time;
            float radius = (0.8f + halfLength * 0.34f) * (0.55f + open * 0.45f);
            float strength = fade * open * (0.28f + Math.min(chargeLevel, 1f) * 0.42f);
            draw.glow(hero, 0.34f + chargeLevel * 0.22f, 0.34f + chargeLevel * 0.22f,
                    ArkFxDraw.STAR_WHITE.withA(strength * 0.8f), ArkFxDraw.VIOLET.withA(0f), 32);
            for (int orbit = 0; orbit < 2; orbit++) {
                float orbitRadius = radius * (orbit == 0 ? 0.72f : 1f);
                float rotation = phase + tm * (orbit == 0 ? 0.045f : -0.031f) + orbit * 0.7f;
                Col colour = orbit == 0 ? ArkFxDraw.STAR_GOLD : ArkFxDraw.CYAN;
                int segments = 8;
                for (int i = 0; i < segments; i++) {
                    float startAngle = rotation + i * TAU / segments;
                    float span = TAU / segments * (0.42f + 0.12f * Mth.sin(tm * 0.08f + i));
                    Vec3 from = hero.add(draw.right.scale(Mth.cos(startAngle) * orbitRadius))
                            .add(draw.up.scale(Mth.sin(startAngle) * orbitRadius));
                    Vec3 to = hero.add(draw.right.scale(Mth.cos(startAngle + span) * orbitRadius))
                            .add(draw.up.scale(Mth.sin(startAngle + span) * orbitRadius));
                    draw.beam(from, to, 0.012f, 0.012f, colour.withA(strength * 0.45f),
                            colour.withA(strength * 0.12f), true);
                    if ((i + orbit) % 2 == 0) {
                        float runeSize = 0.075f + chargeLevel * 0.025f;
                        draw.sparkle(to, runeSize, runeSize * 0.28f, startAngle + (float) Math.PI * 0.5f,
                                ArkFxDraw.STAR_WHITE.withA(strength * 0.75f), colour.withA(strength * 0.36f));
                    }
                }
            }
        }

        private void renderWake(ArkFxDraw draw, float fade, float widthScale, float phase) {
            if (widthScale <= 0.002f) return;
            Vec3 along = axis.scale(1d / length);
            Vec3 wakeStart = start.add(along.scale(Math.min(0.8d, length * 0.35d)));
            Vec3 wakeVector = end.subtract(wakeStart);
            if (wakeVector.lengthSqr() < 1.0E-4) return;
            int samples = 20;
            Vec3[] points = new Vec3[samples];
            float[] widths = new float[samples];
            Col[] colours = new Col[samples];
            float tm = (float) draw.time;
            for (int i = 0; i < samples; i++) {
                float t = i / (float) (samples - 1);
                float env = (float) Math.pow(Math.max(0f, Mth.sin((float) Math.PI * t)), 0.65d);
                points[i] = wakeStart.add(wakeVector.scale(t));
                widths[i] = (0.035f + charges * 0.007f) * env * widthScale * reach;
                Col colour = ArkFxDraw.HOT_PINK.mix(ArkFxDraw.CYAN,
                        0.22f + 0.22f * Mth.sin(t * 9f + tm * 0.5f + phase));
                colours[i] = colour.withA(fade * (0.12f + 0.28f * env));
            }
            draw.strip(points, widths, colours, 0f, true);
        }

        private void renderCracks(ArkFxDraw draw, float fade, float widthBase, float extent, float halfLength,
                                  Vec3 heroDir, Vec3 heroPerp, float phase) {
            if (extent <= 0.002f) return;
            float tm = (float) draw.time;
            long frameSeed = seed ^ ((long) (tm * 1.35f) * 0x9E3779B97F4A7C15L);
            int branches = 4 + charges / 3;
            for (int sign = -1; sign <= 1; sign += 2) {
                for (int k = 0; k < branches; k++) {
                    float s = -0.78f + 1.56f * (k + 0.5f) / branches +
                            (float) ArkFxDraw.noise(seed, k + sign * 17) * 0.05f;
                    s = Mth.clamp(s, -0.9f, 0.9f);
                    float env = (float) Math.pow(Math.max(0f, 1f - (float) Math.pow(Math.abs(s), 1.55d)), 0.78d);
                    float sway = widthBase * 0.15f * Mth.sin(s * 7.3f + tm * 0.35f + phase) * (1f - s * s);
                    Vec3 root = hero.add(heroDir.scale(s * halfLength))
                            .add(heroPerp.scale(sway + sign * widthBase * env * 0.68f));
                    float flicker = 0.55f + 0.45f * Mth.sin(tm * 0.95f + k * 2.17f + sign * 1.3f + phase);
                    float branchLength = (0.32f + charges * 0.032f) *
                            (0.55f + 0.45f * ArkFxDraw.hash(seed, k + sign * 53)) * flicker * extent;
                    if (branchLength <= 0.015f) continue;
                    Vec3 out = heroPerp.scale(sign)
                            .add(heroDir.scale((float) ArkFxDraw.noise(seed, k + sign * 31) * 0.55f)).normalize();
                    Col tint = k % 3 == 0 ? ArkFxDraw.CYAN : k % 3 == 1 ? ArkFxDraw.VIOLET : ArkFxDraw.HOT_PINK;
                    draw.lightning(root, root.add(out.scale(branchLength)), 0.03f, 0f,
                            ArkFxDraw.STAR_WHITE.mix(tint, 0.58f).withA(fade * 0.8f), tint.withA(0f),
                            frameSeed + k * 97L + sign * 13L, branchLength * 0.26f, 6);
                }
                float flicker = 0.55f + 0.45f * Mth.sin(tm * 1.1f + sign * 1.4f + phase);
                float crackLength = (0.5f + charges * 0.035f) * flicker * extent;
                Vec3 root = hero.add(heroDir.scale(sign * halfLength * 0.92f));
                Vec3 out = heroDir.scale(sign).add(heroPerp.scale((float) ArkFxDraw.noise(seed, sign * 7) * 0.35f))
                        .normalize();
                draw.lightning(root, root.add(out.scale(crackLength)), 0.03f, 0f,
                        ArkFxDraw.STAR_WHITE.mix(ArkFxDraw.CYAN, 0.5f).withA(fade * 0.75f), ArkFxDraw.VIOLET.withA(0f),
                        frameSeed + sign * 555L, crackLength * 0.28f, 5);
            }
        }

        private void renderStitches(ArkFxDraw draw, float age, float fade, float widthBase, float halfLength,
                                    Vec3 heroDir, Vec3 heroPerp, float phase) {
            if (age <= 23f) return;
            float progress = clamp01((age - 23f) / 12f);
            float tm = (float) draw.time;
            int count = 7 + charges / 3;
            for (int k = 0; k < count; k++) {
                float s = -0.84f + 1.68f * k / (count - 1f);
                float threshold = (1f - Math.abs(s)) * 0.82f;
                float local = (progress - threshold) / 0.16f;
                if (local <= 0f) continue;
                float a = clamp01(local) * fade;
                float env = (float) Math.pow(Math.max(0f, 1f - (float) Math.pow(Math.abs(s), 1.55d)), 0.78d);
                float sway = widthBase * 0.15f * Mth.sin(s * 7.3f + tm * 0.35f + phase) * (1f - s * s);
                Vec3 at = hero.add(heroDir.scale(s * halfLength)).add(heroPerp.scale(sway));
                float reach = Math.max(widthBase * env * 1.65f, 0.045f) * (1f - progress * 0.25f) + 0.018f;
                Vec3 across = heroPerp.scale(reach);
                Col stitchColour = k % 3 == 0 ? ArkFxDraw.ICE : k % 3 == 1 ? ArkFxDraw.STAR_GOLD : ArkFxDraw.HOT_PINK;
                draw.beam(at.subtract(across), at.add(across), 0.036f, 0.036f, stitchColour.withA(a * 0.9f),
                        stitchColour.withA(a * 0.9f), true);
                draw.beam(at.subtract(across), at.add(across), 0.014f, 0.014f, ArkFxDraw.STAR_WHITE.withA(a),
                        ArkFxDraw.STAR_WHITE.withA(a), true);
                float twinkle = 0.65f + 0.35f * Mth.sin(tm * 0.75f + k * 1.4f);
                draw.sparkle(at, 0.075f * (0.8f + 0.2f * twinkle), 0.022f, progress * 0.4f + k,
                        ArkFxDraw.STAR_WHITE.withA(a * twinkle), stitchColour.withA(a * 0.4f * twinkle));
            }
        }

        private void renderRiftStars(ArkFxDraw draw, float fade, float widthBase, float halfLength,
                                     Vec3 heroDir, Vec3 heroPerp, float phase, float chargeLevel) {
            int count = 10 + charges / 2;
            float tm = (float) draw.time;
            for (int k = 0; k < count; k++) {
                float s = (float) ArkFxDraw.noise(seed, k + 700);
                float env = (float) Math.pow(Math.max(0f, 1f - (float) Math.pow(Math.abs(s), 1.55d)), 0.78d);
                float phaseStar = ((float) (draw.time * 0.025d) + ArkFxDraw.hash(seed, k + 300)) % 1f;
                if (phaseStar < 0f) phaseStar += 1f;
                float sideSign = ArkFxDraw.hash(seed, k + 400) > 0.5f ? 1f : -1f;
                float sway = widthBase * 0.15f * Mth.sin(s * 7.3f + tm * 0.35f + phase) * (1f - s * s);
                Vec3 base = hero.add(heroDir.scale(s * halfLength)).add(heroPerp.scale(sway));
                float dist = widthBase * env * 0.7f + 0.06f + phaseStar * (0.52f + charges * 0.025f) * reach;
                Vec3 position = base.add(heroPerp.scale(sideSign * dist))
                        .add(heroDir.scale(ArkFxDraw.noise(seed, k + 500) * 0.22f * phaseStar));
                float twinkle = 0.55f + 0.45f * Mth.sin(tm * 0.32f + k * 1.9f + phaseStar);
                float a = fade * (1f - phaseStar) * (0.55f + 0.45f * twinkle) * 0.85f;
                float size = (0.055f + 0.07f * ArkFxDraw.hash(seed, k + 600)) * (1f + chargeLevel * 0.2f) *
                        (0.7f + 0.3f * twinkle) * (0.7f + 0.3f * reach);
                Col colour = k % 3 == 0 ? ArkFxDraw.STAR_GOLD : k % 3 == 1 ? ArkFxDraw.ICE : ArkFxDraw.HOT_PINK;
                draw.sparkle(position, size, size * 0.3f, tm * 0.03f + k,
                        ArkFxDraw.STAR_WHITE.mix(colour, 0.45f).withA(a),
                        colour.withA(a * 0.38f));
            }
        }
    }

    // Dash through the Big Rip: warp streaks plus five comet-bolts circling the traveller.
    private static final class DashFx extends FxEffect {

        private final int playerId;
        private final Vec3 origin;
        private final Vec3 direction;
        private final long seed;

        DashFx(Fx fx, double now) {
            super(now);
            playerId = fx.playerId();
            origin = fx.position();
            direction = directionOr(fx.direction(), new Vec3(0d, 0d, 1d));
            seed = seedOf(origin.x, origin.z, playerId) ^ 0xA54FF53A5F1D36F1L;
        }

        @Override
        Vec3 focus() {
            return origin;
        }

        @Override
        boolean expired(double now) {
            return now - startTick > 13d;
        }

        @Override
        float shake(float age) {
            if (age < 0f || age >= 6f) return 0f;
            float fade = 1f - age / 6f;
            return 0.42f * fade * fade;
        }

        @Override
        void render(ArkFxDraw draw, float partialTick, float age) {
            if (age < 0f || age > 13f) return;
            Minecraft minecraft = Minecraft.getInstance();
            ClientLevel level = minecraft.level;
            if (level == null) return;
            boolean self = minecraft.player != null && minecraft.player.getId() == playerId;
            boolean firstPerson = self &&
                    draw.camera.distanceToSqr(minecraft.player.getEyePosition(partialTick)) < 0.09d;
            Entity entity = level.getEntity(playerId);
            Vec3 center;
            if (firstPerson) {
                center = draw.camera.add(direction.scale(1.55d)).add(draw.up.scale(-0.12d));
            } else if (entity != null) {
                center = entity.getPosition(partialTick).add(0d, entity.getBbHeight() * 0.58d, 0d)
                        .add(direction.scale(0.2d));
            } else {
                center = origin.add(direction.scale(1.2d)).add(0d, -0.4d, 0d);
            }
            float p = clamp01(age / 13f);
            float fade = (1f - p) * (1f - p);
            float appear = clamp01(age / 0.5f);
            float intensity = firstPerson ? 0.7f : 1f;
            float a = fade * appear * intensity;
            float out = easeOutCubic(clamp01(age / 8f));
            draw.screenGlow(center, 0.42f + 1.15f * out, ArkFxDraw.ICE.mix(ArkFxDraw.WHITE, 0.5f).withA(a * 0.85f),
                    ArkFxDraw.CYAN.withA(0f));
            draw.screenRing(center, 0.35f + 1.75f * out, 0.07f * (1f - p) + 0.015f, ArkFxDraw.CYAN.withA(a * 0.7f), 40);
            draw.screenRing(center, 0.25f + 1.25f * out, 0.04f * (1f - p) + 0.01f, ArkFxDraw.STAR_GOLD.withA(a * 0.55f),
                    36);
            float tm = (float) draw.time;
            for (int k = 0; k < 14; k++) {
                float angle = k * GOLDEN_ANGLE + (float) ArkFxDraw.noise(seed, k) * 0.35f;
                Vec3 radial = screenDirection(draw, angle);
                float r0 = 0.25f + (0.4f + 1.1f * ArkFxDraw.hash(seed, k + 40)) * out;
                float len = (0.45f + 0.65f * ArkFxDraw.hash(seed, k + 60)) * (1f - p * 0.3f) *
                        (firstPerson ? 0.72f : 1f);
                Vec3 from = center.add(radial.scale(r0));
                Vec3 to = center.add(radial.scale(r0 + len));
                Col streak = k % 3 == 0 ? ArkFxDraw.STAR_GOLD : k % 3 == 1 ? ArkFxDraw.ICE : ArkFxDraw.CYAN;
                draw.beam(from, to, 0.008f, 0.045f * (1f - p * 0.6f), streak.withA(0f), streak.withA(a * 0.65f), true);
            }
            for (int k = 0; k < 5; k++) {
                float angle = k * TAU / 5f + age * 0.27f + (float) ArkFxDraw.noise(seed, k + 90) * 0.15f;
                float orbitRadius = (0.48f + 0.92f * out) * (firstPerson ? 0.82f : 1f);
                Vec3 position = center.add(draw.right.scale(Mth.cos(angle) * orbitRadius))
                        .add(draw.up.scale(Mth.sin(angle) * orbitRadius * 0.82f));
                Col colour = k == 0 ? ArkFxDraw.STAR_GOLD : k == 1 ? ArkFxDraw.ICE :
                        k == 2 ? ArkFxDraw.HOT_PINK : k == 3 ? ArkFxDraw.CYAN : ArkFxDraw.VIOLET;
                float boltAlpha = a * (0.75f + 0.25f * Mth.sin(tm * 0.55f + k));
                Vec3 tangent = draw.right.scale(-Mth.sin(angle)).add(draw.up.scale(Mth.cos(angle) * 0.82f)).normalize();
                Vec3 tail = position.subtract(tangent.scale(0.42d * (1f - p * 0.35f)));
                draw.beam(tail, position, 0.003f, 0.065f, colour.withA(0f), colour.withA(boltAlpha * 0.85f), true);
                draw.sparkle(position, (0.14f + 0.035f * (1f - p)) * (firstPerson ? 0.8f : 1f), 0.045f,
                        age * 0.12f + k * 1.2f,
                        ArkFxDraw.STAR_WHITE.mix(colour, 0.35f).withA(boltAlpha), colour.withA(boltAlpha * 0.42f));
            }
        }
    }

    // ---------------------------------------------------------------------
    // Charge readout in the world: rainbow star-motes orbit the weapon hand, one hue per stored charge.
    // ---------------------------------------------------------------------

    private static void renderChargeAura(ArkFxDraw draw, ClientLevel level, float partialTick, double time) {
        Minecraft minecraft = Minecraft.getInstance();
        float tm = (float) time;
        for (AbstractClientPlayer player : level.players()) {
            ItemStack stack = player.getMainHandItem();
            if (!(stack.getItem() instanceof ArkOfHomoItem)) continue;
            int charges = ArkOfHomoItem.getCharge(stack);
            if (charges <= 0) continue;
            Vec3 eye = player.getEyePosition(partialTick);
            boolean firstPerson = minecraft.player == player && draw.camera.distanceToSqr(eye) < 0.09d;
            Vec3 anchor;
            if (firstPerson) {
                anchor = draw.camera.add(draw.look.scale(0.78d)).add(draw.right.scale(0.42d))
                        .add(draw.up.scale(-0.34d));
            } else {
                Vec3 view = directionOr(player.getViewVector(partialTick), new Vec3(0d, 0d, 1d));
                Vec3 side = view.cross(new Vec3(0d, 1d, 0d));
                if (side.lengthSqr() < 1.0E-6) side = draw.right;
                side = side.normalize();
                anchor = eye.add(view.scale(0.28d)).add(side.scale(0.34d)).add(0d, -0.34d, 0d);
            }
            int count = Math.min(12, 3 + charges / 2);
            long seed = player.getUUID().getLeastSignificantBits() ^ 0x510E527FADE682D1L;
            for (int j = 0; j < count; j++) {
                float speed = 0.045f + 0.03f * ArkFxDraw.hash(seed, j + 17);
                float angle = tm * speed + j * GOLDEN_ANGLE;
                float radius = (firstPerson ? 0.20f : 0.4f) * (0.75f + 0.35f * Mth.sin(tm * 0.08f + j * 1.7f));
                float rise = (tm * (0.018f + 0.01f * ArkFxDraw.hash(seed, j + 31)) + j * 0.37f) % 1f;
                float vertical = (rise - 0.35f) * (firstPerson ? 0.65f : 1.05f);
                Vec3 position = anchor.add(Mth.cos(angle) * radius, vertical, Mth.sin(angle) * radius);
                float twinkle = 0.55f + 0.45f * Mth.sin(tm * 0.32f + j * 2.1f + (float) (seed % 23L));
                float alpha = clamp01(Mth.sin((float) Math.PI * rise) * twinkle * 0.9f);
                Col colour = j % 5 == 0 ? ArkFxDraw.STAR_GOLD :
                        j % 3 == 0 ? ArkFxDraw.HOT_PINK : ArkFxDraw.CYAN;
                float size = (firstPerson ? 0.047f : 0.066f) * (0.65f + 0.55f * twinkle) * (1f + charges / 32f);
                draw.sparkle(position, size, size * 0.32f, angle + tm * 0.03f,
                        ArkFxDraw.STAR_WHITE.mix(colour, 0.42f).withA(alpha), colour.withA(alpha * 0.4f));
            }
        }
    }
}
