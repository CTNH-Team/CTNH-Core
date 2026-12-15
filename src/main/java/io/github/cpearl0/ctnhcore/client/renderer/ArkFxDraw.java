package io.github.cpearl0.ctnhcore.client.renderer;

import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;

/**
 * Stateless, camera-aware additive geometry used by the Ark of Homo effect renderer.
 * All primitives are built from quads so they can share {@code RenderType.lightning()}
 * with vanilla lightning and are lit purely by their vertex colours.
 */
@OnlyIn(Dist.CLIENT)
public final class ArkFxDraw {

    public static final Col WHITE = new Col(1f, 1f, 1f, 1f);
    public static final Col STAR_GOLD = new Col(1f, 0.78f, 0.32f, 1f);
    public static final Col STAR_WHITE = new Col(1f, 0.96f, 0.84f, 1f);
    public static final Col ROSE = new Col(1f, 0.2f, 0.48f, 1f);
    public static final Col HOT_PINK = new Col(1f, 0.31f, 0.62f, 1f);
    public static final Col CRIMSON = new Col(0.78f, 0.07f, 0.28f, 1f);
    public static final Col CYAN = new Col(0.18f, 0.83f, 1f, 1f);
    public static final Col ICE = new Col(0.72f, 0.96f, 1f, 1f);
    public static final Col AZURE = new Col(0.12f, 0.48f, 0.87f, 1f);
    public static final Col VIOLET = new Col(0.48f, 0.25f, 0.86f, 1f);
    public static final Col VIOLET_DEEP = new Col(0.12f, 0.08f, 0.34f, 1f);

    public final Matrix4f pose;
    public final VertexConsumer buffer;
    public final Vec3 camera;
    public final Vec3 look;
    public final Vec3 right;
    public final Vec3 up;
    public final double time;

    public ArkFxDraw(Matrix4f pose, Camera camera, VertexConsumer buffer, double time) {
        this.pose = pose;
        this.buffer = buffer;
        this.time = time;
        this.camera = camera.getPosition();
        this.look = vec(camera.getLookVector()).normalize();
        this.up = vec(camera.getUpVector()).normalize();
        this.right = vec(camera.getLeftVector()).scale(-1d).normalize();
    }

    private static Vec3 vec(org.joml.Vector3f v) {
        return new Vec3(v.x(), v.y(), v.z());
    }

    /** Smooth, deterministic noise in [-1, 1]. */
    public static float noise(long seed, int index) {
        long x = seed + (index + 1L) * 0x9E3779B97F4A7C15L;
        x = (x ^ (x >>> 30)) * 0xBF58476D1CE4E5B9L;
        x = (x ^ (x >>> 27)) * 0x94D049BB133111EBL;
        x ^= x >>> 31;
        return ((x >>> 40) & 0xFFFFFF) / (float) 0xFFFFFF * 2f - 1f;
    }

    public static float hash(long seed, int index) {
        return noise(seed, index) * 0.5f + 0.5f;
    }

    public static Col rainbow(float hue, float alpha) {
        int rgb = Mth.hsvToRgb((hue % 1f + 1f) % 1f, 0.62f, 1f);
        return new Col((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, alpha);
    }

    private void vertex(Vec3 p, Col c) {
        buffer.vertex(pose, (float) (p.x - camera.x), (float) (p.y - camera.y), (float) (p.z - camera.z))
                .color(c.r, c.g, c.b, c.a).endVertex();
    }

    public void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Col ca, Col cb, Col cc, Col cd, boolean doubleSided) {
        vertex(a, ca);
        vertex(b, cb);
        vertex(c, cc);
        vertex(d, cd);
        if (doubleSided) {
            vertex(a, ca);
            vertex(d, cd);
            vertex(c, cc);
            vertex(b, cb);
        }
    }

    /** Camera-facing ribbon between two points. Widths are half widths in world blocks. */
    public void beam(Vec3 a, Vec3 b, float widthA, float widthB, Col ca, Col cb, boolean doubleSided) {
        Vec3 direction = b.subtract(a);
        if (direction.lengthSqr() < 1.0E-10) return;
        Vec3 side = sideOf(direction);
        Vec3 wa = side.scale(widthA);
        Vec3 wb = side.scale(widthB);
        quad(a.subtract(wa), a.add(wa), b.add(wb), b.subtract(wb), ca, ca, cb, cb, doubleSided);
    }

    private Vec3 sideOf(Vec3 tangent) {
        Vec3 side = tangent.cross(look);
        if (side.lengthSqr() < 1.0E-8) return right;
        return side.normalize();
    }

    /**
     * Variable-width ribbon following a polyline. Each sample carries its own half width and colour.
     * The ribbon turns its broad face towards the camera, so it stays readable from any view angle.
     */
    public void strip(Vec3[] points, float[] halfWidths, Col[] colours, float lateralOffset, boolean doubleSided) {
        int count = points.length;
        if (count < 2) return;
        Vec3[] edges = new Vec3[count];
        for (int i = 0; i < count; i++) {
            Vec3 tangent = points[Math.min(i + 1, count - 1)].subtract(points[Math.max(i - 1, 0)]);
            if (tangent.lengthSqr() < 1.0E-10) tangent = points[i].subtract(points[Math.max(i - 1, 0)]);
            Vec3 side = sideOf(tangent);
            edges[i] = side.scale(lateralOffset);
        }
        for (int i = 0; i < count - 1; i++) {
            Vec3 sideA = sideOf(points[Math.min(i + 1, count - 1)].subtract(points[i]));
            Vec3 sideB = sideA;
            if (i + 2 < count) sideB = sideOf(points[i + 2].subtract(points[i + 1]));
            Vec3 a = points[i].add(edges[i]);
            Vec3 b = points[i + 1].add(edges[i + 1]);
            float wa = halfWidths[i];
            float wb = halfWidths[i + 1];
            Col ca = colours[i];
            Col cb = colours[i + 1];
            if ((wa <= 0f && wb <= 0f) || (ca.a <= 0.001f && cb.a <= 0.001f)) continue;
            quad(a.add(sideA.scale(wa)), a.subtract(sideA.scale(wa)), b.subtract(sideB.scale(wb)),
                    b.add(sideB.scale(wb)), ca, ca, cb, cb, doubleSided);
        }
    }

    /** Camera-facing annulus between two radii. */
    public void annulus(Vec3 center, Vec3 axisU, Vec3 axisV, float innerRadius, float outerRadius,
                        Col inner, Col outer, int segments, boolean doubleSided) {
        if (outerRadius <= 0f || innerRadius >= outerRadius) return;
        Vec3 previousInner = null;
        Vec3 previousOuter = null;
        for (int i = 0; i <= segments; i++) {
            float angle = (float) (Math.PI * 2d * i / segments);
            float cs = Mth.cos(angle);
            float sn = Mth.sin(angle);
            Vec3 radial = axisU.scale(cs).add(axisV.scale(sn));
            Vec3 currentInner = center.add(radial.scale(innerRadius));
            Vec3 currentOuter = center.add(radial.scale(outerRadius));
            if (i > 0) {
                quad(previousInner, currentInner, currentOuter, previousOuter, inner, inner, outer, outer, doubleSided);
            }
            previousInner = currentInner;
            previousOuter = currentOuter;
        }
    }

    public void ring(Vec3 center, Vec3 axisU, Vec3 axisV, float radius, float thickness, Col colour, int segments) {
        if (colour.a <= 0.001f || radius <= 0f) return;
        float inner = Math.max(0f, radius - thickness * 0.5f);
        annulus(center, axisU, axisV, inner, radius + thickness * 0.5f, colour, colour, segments, true);
    }

    public void screenRing(Vec3 center, float radius, float thickness, Col colour, int segments) {
        ring(center, right, up, radius, thickness, colour, segments);
    }

    /** Soft radial bloom. Alpha and tint blend from the white-hot core to a transparent rim. */
    public void glow(Vec3 center, float radiusX, float radiusY, Col inner, Col outer, int segments) {
        if (radiusX <= 0f || radiusY <= 0f || inner.a <= 0.001f) return;
        final int rings = 6;
        for (int r = 0; r < rings; r++) {
            float t0 = r / (float) rings;
            float t1 = (r + 1) / (float) rings;
            Col c0 = inner.mix(outer, t0);
            Col c1 = inner.mix(outer, t1);
            if (r == 0) {
                annulus(center, right.scale(radiusX), up.scale(radiusY), 0f, t1, inner, c1, segments, true);
            } else {
                annulus(center, right.scale(radiusX), up.scale(radiusY), t0, t1, c0, c1, segments, true);
            }
        }
    }

    public void screenGlow(Vec3 center, float radius, Col inner, Col outer) {
        glow(center, radius, radius, inner, outer, 32);
    }

    private void diamond(Vec3 center, Vec3 direction, Vec3 perpendicular, float halfLength, float halfWidth,
                         Col tips, Col sides, boolean doubleSided) {
        Vec3 tipA = center.add(direction.scale(halfLength));
        Vec3 sideA = center.add(perpendicular.scale(halfWidth));
        Vec3 tipB = center.subtract(direction.scale(halfLength));
        Vec3 sideB = center.subtract(perpendicular.scale(halfWidth));
        quad(tipA, sideA, tipB, sideB, tips, sides, tips, sides, doubleSided);
    }

    /** Four-pointed twinkle made from two crossed, tapered diamonds. */
    public void sparkle(Vec3 center, float length, float thickness, float rotation, Col core, Col halo) {
        if (core.a <= 0.001f || length <= 0f) return;
        float cs = Mth.cos(rotation);
        float sn = Mth.sin(rotation);
        Vec3 direction = right.scale(cs).add(up.scale(sn));
        Vec3 perpendicular = up.scale(cs).subtract(right.scale(sn));
        if (halo.a > 0.001f) {
            diamond(center, direction, perpendicular, length * 1.9f, thickness * 2.7f,
                    halo.withA(halo.a * 0.22f), halo, true);
            diamond(center, perpendicular, direction.scale(-1d), length * 1.15f, thickness * 1.65f,
                    halo.withA(halo.a * 0.25f), halo.withA(halo.a * 0.72f), true);
        }
        diamond(center, direction, perpendicular, length, thickness, core.withA(core.a * 0.15f), core, true);
        diamond(center, perpendicular, direction.scale(-1d), length * 0.52f, thickness * 0.62f,
                core.withA(core.a * 0.25f), core.withA(core.a * 0.9f), true);
    }

    /** Tapered, camera-facing ray with a bright base at {@code innerRadius}. Direction must be unit length. */
    public void ray(Vec3 center, Vec3 direction, float innerRadius, float outerRadius, float halfWidth,
                    Col inner, Col outer) {
        if (outerRadius <= innerRadius || halfWidth <= 0f || (inner.a <= 0.001f && outer.a <= 0.001f)) return;
        Vec3 side = sideOf(direction);
        Vec3 base = center.add(direction.scale(innerRadius));
        Vec3 tip = center.add(direction.scale(outerRadius));
        Vec3 back = center.add(direction.scale(Math.max(0d, innerRadius - halfWidth * 1.6d)));
        quad(tip, base.add(side.scale(halfWidth)), back, base.subtract(side.scale(halfWidth)),
                outer, inner, inner.withA(inner.a * 0.55f), inner, true);
    }

    /** Jagged additive lightning ribbon from {@code from} to {@code to}. */
    public void lightning(Vec3 from, Vec3 to, float startWidth, float endWidth, Col head, Col tail,
                          long seed, float jitter, int samples) {
        Vec3 axis = to.subtract(from);
        if (axis.lengthSqr() < 1.0E-10 || samples < 2) return;
        Vec3 side = sideOf(axis);
        Vec3[] points = new Vec3[samples];
        float[] widths = new float[samples];
        Col[] colours = new Col[samples];
        for (int i = 0; i < samples; i++) {
            float t = i / (float) (samples - 1);
            float sway = i == 0 || i == samples - 1 ? 0f : noise(seed, i) * jitter * Mth.sin(t * (float) Math.PI);
            points[i] = from.add(axis.scale(t)).add(side.scale(sway));
            widths[i] = Mth.lerp(t, startWidth, endWidth);
            colours[i] = head.mix(tail, t);
        }
        strip(points, widths, colours, 0f, true);
    }

    public static final class Col {

        public final float r;
        public final float g;
        public final float b;
        public final float a;

        public Col(float r, float g, float b, float a) {
            this.r = r;
            this.g = g;
            this.b = b;
            this.a = a;
        }

        public Col withA(float alpha) {
            return new Col(r, g, b, Mth.clamp(alpha, 0f, 1f));
        }

        public Col mix(Col other, float t) {
            float f = Mth.clamp(t, 0f, 1f);
            return new Col(Mth.lerp(f, r, other.r), Mth.lerp(f, g, other.g), Mth.lerp(f, b, other.b),
                    Mth.lerp(f, a, other.a));
        }

        public Col scaleAlpha(float factor) {
            return withA(a * factor);
        }
    }
}
