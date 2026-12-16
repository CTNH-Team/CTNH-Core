package io.github.cpearl0.ctnhcore.common.item;

import io.github.cpearl0.ctnhcore.common.network.ArkOfHomoNetwork;
import io.github.cpearl0.ctnhcore.common.network.ArkOfHomoNetwork.Action;
import io.github.cpearl0.ctnhcore.common.network.ArkOfHomoNetwork.FxEvent;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

public final class ArkOfHomoCombat {

    static final int PROJECTILE_REDUCTION = 120;
    static final int DASH_THRESHOLD = 5;

    private static final int SWINGS = 4;
    private static final int STRIKE_INTERVAL = 11;
    private static final int COMBO_TIMEOUT = 32;
    private static final int BLADE_LIFETIME = 36;
    private static final int PARRY_WINDOW = 8;
    private static final int PARRY_COOLDOWN = 22;
    private static final int PARRY_IMMUNITY = 12;
    private static final int PROJECTILE_WEAKNESS = 20;
    private static final int RIFT_LIFETIME = 36;
    private static final double BLADE_RANGE = 16;
    private static final int FX_CHARGED = 4;
    private static final int FX_HIT = 8;
    private static final int FX_DASH = 0x100;

    // 按键和招式时序属于玩家，只有充能随物品保存。
    private static final Map<ServerPlayer, State> STATES = new WeakHashMap<>();
    private static final Map<Projectile, Long> WEAKENED_PROJECTILES = new WeakHashMap<>();

    private ArkOfHomoCombat() {}

    public static void handleInput(ServerPlayer player, Action action) {
        long now = player.serverLevel().getGameTime();
        State state = STATES.get(player);
        if (action == Action.CANCEL || action == Action.RELEASE) {
            if (state == null) return;
            state.attackHeld = false;
            if (state.blade != null) {
                boolean snapped = false;
                if (action == Action.RELEASE && state.hasWeapon(player) && now < state.blade.expires) {
                    snap(player, state.blade);
                    snapped = true;
                }
                if (!snapped) {
                    ArkOfHomoNetwork.sendFx(player, FxEvent.BLADE_END, state.blade.position, Vec3.ZERO, 0);
                }
                state.blade = null;
            }
            if (action == Action.CANCEL) state.combo = 0;
            return;
        }
        if (!canFight(player)) return;
        if (state == null || !state.dimension.equals(player.level().dimension())) {
            state = new State(player);
            STATES.put(player, state);
        } else if (!state.hasWeapon(player)) {
            state.unbind(player);
            state.stack = player.getMainHandItem();
        }

        if (action == Action.ATTACK) {
            if (state.attackHeld || state.blade != null || now < state.guardUntil) return;
            state.attackHeld = true;
            if (now >= state.nextStrike) strike(player, state, now);
        } else if (now >= state.nextUse) {
            state.attackHeld = false;
            state.combo = 0;
            state.blade = null;
            state.nextUse = now + PARRY_COOLDOWN;
            state.nextStrike = Math.max(state.nextStrike, now + PARRY_WINDOW);
            int charges = ArkOfHomoItem.getCharge(state.stack);
            player.swing(InteractionHand.MAIN_HAND, true);
            if (charges > 0) {
                openRift(player, state, charges, action == Action.USE_FORWARD && charges > DASH_THRESHOLD, now);
            } else {
                state.guardUntil = now + PARRY_WINDOW;
                state.parryRewarded = false;
                state.parriedFoe = false;
                ArkOfHomoNetwork.sendFx(player, FxEvent.PARRY, player.getEyePosition(), player.getLookAngle(), 0);
                sound(player, player.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.35f);
                sound(player, player.getEyePosition(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.95f, 0.42f);
                boolean hit = false;
                for (LivingEntity target : near(player, player.getEyePosition(), 3.5)) {
                    if (inFront(player, target, 3.5, 0.6)) {
                        hit |= target.hurt(player.damageSources().playerAttack(player), damage(player, 0.45f));
                    }
                }
                if (hit) rewardParry(player, state, now, true);
                guardProjectiles(player, state, now);
            }
        }
    }

    public static void tick(ServerPlayer player) {
        State state = STATES.get(player);
        if (state == null) return;
        if (!player.isAlive() || player.isSpectator() || !state.dimension.equals(player.level().dimension())) {
            forget(player);
            return;
        }
        long now = player.serverLevel().getGameTime();
        if (!state.hasWeapon(player)) state.unbind(player);
        if (state.stack != null) {
            if (state.blade != null) {
                if (now >= state.blade.expires) {
                    ArkOfHomoNetwork.sendFx(player, FxEvent.BLADE_END, state.blade.position, Vec3.ZERO, 0);
                    state.blade = null;
                } else {
                    steerBlade(player, state.blade, now);
                    if (now >= state.blade.expires) {
                        ArkOfHomoNetwork.sendFx(player, FxEvent.BLADE_END, state.blade.position, Vec3.ZERO, 0);
                        state.blade = null;
                    }
                }
            }
            if (now < state.guardUntil) guardProjectiles(player, state, now);
            if (state.attackHeld && state.combo > 0 && now >= state.nextStrike) strike(player, state, now);
        }
        if (state.rift != null) {
            if (now >= state.rift.expires) {
                state.rift = null;
            } else if ((state.rift.expires - now) % 3 == 0) {
                tickRift(player, state.rift, now);
            }
        }
        if (!state.attackHeld && state.blade == null && state.rift == null &&
                now >= Math.max(state.immuneUntil, Math.max(state.nextUse, state.nextStrike + COMBO_TIMEOUT))) {
            forget(player);
        }
    }

    public static void forget(ServerPlayer player) {
        STATES.remove(player);
    }

    public static boolean blocksAttack(ServerPlayer player, DamageSource source) {
        State state = STATES.get(player);
        if (state == null || !state.dimension.equals(player.level().dimension()) ||
                source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return false;

        long now = player.serverLevel().getGameTime();
        if (now < state.guardUntil && state.hasWeapon(player)) {
            if (source.getDirectEntity() instanceof Projectile projectile &&
                    incomingProjectile(player, projectile)) {
                blockProjectile(player, state, projectile, now);
            } else if (source.getDirectEntity() instanceof LivingEntity attacker &&
                    canHit(player, attacker) && inFront(player, attacker, 4, 0.6)) {
                        rewardParry(player, state, now, true);
                    }
        }
        return now < state.immuneUntil;
    }

    public static float reduceProjectileDamage(DamageSource source, float amount) {
        if (source.getDirectEntity() instanceof Projectile projectile) {
            Long until = WEAKENED_PROJECTILES.get(projectile);
            if (until != null) {
                if (projectile.level().getGameTime() < until) return Math.max(0f, amount - PROJECTILE_REDUCTION);
                WEAKENED_PROJECTILES.remove(projectile);
            }
        }
        return amount;
    }

    private static boolean canFight(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.isShiftKeyDown() &&
                !player.isUsingItem() && player.containerMenu == player.inventoryMenu &&
                player.getMainHandItem().getItem() instanceof ArkOfHomoItem;
    }

    private static void strike(ServerPlayer player, State state, long now) {
        if (now >= state.nextStrike + COMBO_TIMEOUT) state.combo = 0;
        state.nextStrike = now + STRIKE_INTERVAL;
        int charges = ArkOfHomoItem.getCharge(state.stack);
        ArkOfHomoItem.setCharge(state.stack, charges - 1);
        boolean empowered = charges > 0;
        float baseDamage = damage(player, empowered ? 1.35f : 1f);
        Vec3 look = player.getLookAngle();
        int swing = state.combo;
        player.swing(InteractionHand.MAIN_HAND, true);
        if (swing == SWINGS) {
            state.combo = 0;
            Vec3 eye = player.getEyePosition();
            state.blade = new Blade(clip(player, eye, eye.add(look.scale(1.4))), baseDamage,
                    now + BLADE_LIFETIME, empowered);
            wearWeapon(player, state.stack);
            ArkOfHomoNetwork.sendFx(player, FxEvent.THROW, state.blade.position, look, empowered ? 1 : 0);
            sound(player, eye, SoundEvents.TRIDENT_THROW, 1.4f);
            sound(player, eye, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.05f, 0.55f);
            return;
        }

        boolean hit = false;
        for (LivingEntity target : near(player, player.getEyePosition(), 4.5)) {
            if (inFront(player, target, 4.5, 0.45)) {
                hit |= target.hurt(player.damageSources().playerAttack(player), baseDamage * 0.55f);
            }
        }
        int flags = swing | (empowered ? FX_CHARGED : 0) | (hit ? FX_HIT : 0);
        ArkOfHomoNetwork.sendFx(player, FxEvent.SLASH, player.getEyePosition(), look, flags);
        state.combo = swing + 1;
        sound(player, player.position(), SoundEvents.PLAYER_ATTACK_SWEEP, empowered ? 1.35f : 1.1f);
        if (swing % 2 == 1) sound(player, player.position(), SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.8f, 0.52f);
        if (empowered) sound(player, player.position(), SoundEvents.PLAYER_ATTACK_CRIT, 0.95f, 0.72f);
        if (hit) wearWeapon(player, state.stack);
    }

    private static void steerBlade(ServerPlayer player, Blade blade, long now) {
        Vec3 eye = player.getEyePosition();
        Vec3 aim = clip(player, eye, eye.add(player.getLookAngle().scale(BLADE_RANGE)));
        Vec3 delta = aim.subtract(blade.position);
        Vec3 end = delta.lengthSqr() > 1.35 * 1.35 ? blade.position.add(delta.normalize().scale(1.35)) : aim;
        end = clip(player, blade.position, end);
        if (eye.distanceToSqr(end) > BLADE_RANGE * BLADE_RANGE) {
            blade.expires = now;
            return;
        }
        for (LivingEntity target : targetsAlong(player, blade.position, end, 0.75)) {
            if (blade.hit.add(target.getUUID())) {
                target.hurt(player.damageSources().playerAttack(player), blade.damage * 0.8f);
            }
        }
        blade.position = end;
        ArkOfHomoNetwork.sendFx(player, FxEvent.BLADE, end, player.getLookAngle(), blade.empowered ? 1 : 0);
    }

    private static void snap(ServerPlayer player, Blade blade) {
        Vec3 center = blade.position;
        ArkOfHomoNetwork.sendFx(player, FxEvent.SNAP, center, player.getLookAngle(), blade.empowered ? 1 : 0);
        sound(player, center, SoundEvents.GENERIC_EXPLODE, 1.6f);
        sound(player, center, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.45f, 0.62f);
        sound(player, center, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.25f, 0.48f);
        for (LivingEntity target : near(player, center, 3.5)) {
            if (visible(player, center, target.getBoundingBox().getCenter())) {
                target.hurt(player.damageSources().playerAttack(player), blade.damage * 1.65f);
            }
        }
    }

    private static void guardProjectiles(ServerPlayer player, State state, long now) {
        Vec3 eye = player.getEyePosition();
        for (Projectile projectile : player.serverLevel().getEntitiesOfClass(Projectile.class,
                new AABB(eye, eye).inflate(3.5), projectile -> incomingProjectile(player, projectile))) {
            blockProjectile(player, state, projectile, now);
        }
    }

    private static boolean incomingProjectile(ServerPlayer player, Projectile projectile) {
        if (projectile.getOwner() == player || projectile.isRemoved()) return false;
        Vec3 eye = player.getEyePosition();
        Vec3 velocity = projectile.getDeltaMovement();
        if (velocity.lengthSqr() < 0.01) return false;
        // 碰撞事件触发时，弹体可能已越过防线。用前一段轨迹检查来向。
        Vec3 previous = projectile.position().subtract(velocity);
        Vec3 relative = previous.subtract(eye);
        return player.getLookAngle().dot(relative.normalize()) >= 0.45 &&
                velocity.dot(relative) < 0 &&
                distanceToSegmentSqr(player.getBoundingBox().getCenter(), previous,
                        projectile.position().add(velocity.normalize().scale(3))) <= 2.25 &&
                visible(player, eye, projectile.position());
    }

    private static void blockProjectile(ServerPlayer player, State state, Projectile projectile, long now) {
        if (WEAKENED_PROJECTILES.getOrDefault(projectile, 0L) > now) return;
        WEAKENED_PROJECTILES.put(projectile, now + PROJECTILE_WEAKNESS);
        rewardParry(player, state, now, false);
        ArkOfHomoNetwork.sendFx(player, FxEvent.BLOCK, projectile.position(), projectile.getDeltaMovement(), 0);
    }

    private static void rewardParry(ServerPlayer player, State state, long now, boolean foe) {
        if (foe && !state.parriedFoe) {
            state.parriedFoe = true;
            state.immuneUntil = now + PARRY_IMMUNITY;
        }
        if (!state.parryRewarded) {
            state.parryRewarded = true;
            ArkOfHomoItem.setCharge(state.stack, ArkOfHomoItem.MAX_CHARGE);
            Vec3 center = player.position().add(0, player.getBbHeight() * 0.55, 0);
            ArkOfHomoNetwork.sendFx(player, FxEvent.PARRY_SUCCESS, center, player.getLookAngle(), foe ? 1 : 0);
            sound(player, player.position(), SoundEvents.SHIELD_BLOCK, 1.45f);
            sound(player, center, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.35f, 0.8f);
            sound(player, center, SoundEvents.BEACON_POWER_SELECT, 0.9f, 0.62f);
        }
    }

    private static void openRift(ServerPlayer player, State state, int charges, boolean dash, long now) {
        ArkOfHomoItem.setCharge(state.stack, 0);
        Vec3 start = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = clip(player, start, start.add(look.scale(8 + charges * 0.5)));
        state.rift = new Rift(start, end, damage(player, 0.75f + charges * 0.08f), now + RIFT_LIFETIME);
        ArkOfHomoNetwork.sendFx(player, FxEvent.RIFT, start, end.subtract(start), charges | (dash ? FX_DASH : 0));
        tickRift(player, state.rift, now);
        wearWeapon(player, state.stack);
        sound(player, start, SoundEvents.ENDERMAN_TELEPORT, 0.75f);
        sound(player, start, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.0f, 0.55f);
        sound(player, start, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.1f, 0.45f);
        if (dash && start.distanceToSqr(end) > 1) {
            Vec3 motion = look.scale(1.8);
            player.setDeltaMovement(motion.x, Math.max(-0.45, Math.min(0.45, motion.y)), motion.z);
            player.hurtMarked = true;
            sound(player, start, SoundEvents.TRIDENT_RIPTIDE_2, 1.2f);
        }
    }

    private static void tickRift(ServerPlayer player, Rift rift, long now) {
        Vec3 end = clip(player, rift.start, rift.end);
        if ((rift.expires - now) % 12 != 0) return;
        for (LivingEntity target : targetsAlong(player, rift.start, end, 1.15)) {
            target.hurt(player.damageSources().playerAttack(player), rift.damage);
        }
    }

    private static List<LivingEntity> near(ServerPlayer player, Vec3 center, double range) {
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(range),
                target -> canHit(player, target) &&
                        center.distanceToSqr(target.getBoundingBox().getCenter()) <= range * range);
    }

    private static List<LivingEntity> targetsAlong(ServerPlayer player, Vec3 from, Vec3 to, double radius) {
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(radius),
                target -> {
                    if (!canHit(player, target)) return false;
                    Vec3 center = target.getBoundingBox().getCenter();
                    Vec3 nearest = nearestPoint(from, to, center);
                    return target.getBoundingBox().inflate(radius).contains(nearest) &&
                            visible(player, nearest, center);
                });
    }

    private static boolean canHit(ServerPlayer player, LivingEntity target) {
        return target != player && target.isAlive() && !target.isSpectator() && target.isAttackable() &&
                !player.isAlliedTo(target) && !target.isAlliedTo(player) &&
                (!(target instanceof TamableAnimal pet) || !pet.isOwnedBy(player)) &&
                (!(target instanceof Player opponent) || player.canHarmPlayer(opponent));
    }

    private static boolean inFront(ServerPlayer player, LivingEntity target, double distance, double cosine) {
        Vec3 eye = player.getEyePosition();
        Vec3 center = target.getBoundingBox().getCenter();
        Vec3 offset = center.subtract(eye);
        return offset.lengthSqr() <= distance * distance && offset.normalize().dot(player.getLookAngle()) >= cosine &&
                visible(player, eye, center);
    }

    private static double distanceToSegmentSqr(Vec3 point, Vec3 from, Vec3 to) {
        return point.distanceToSqr(nearestPoint(from, to, point));
    }

    private static Vec3 nearestPoint(Vec3 from, Vec3 to, Vec3 point) {
        Vec3 segment = to.subtract(from);
        double length = segment.lengthSqr();
        if (length == 0) return from;
        double fraction = point.subtract(from).dot(segment) / length;
        return from.add(segment.scale(Math.max(0, Math.min(1, fraction))));
    }

    private static Vec3 clip(ServerPlayer player, Vec3 from, Vec3 to) {
        var hit = player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? to : hit.getLocation().lerp(from, 0.01);
    }

    private static boolean visible(ServerPlayer player, Vec3 from, Vec3 to) {
        return player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    private static float damage(ServerPlayer player, float scale) {
        return (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) * scale;
    }

    private static void wearWeapon(ServerPlayer player, ItemStack stack) {
        stack.hurtAndBreak(1, player, owner -> owner.broadcastBreakEvent(InteractionHand.MAIN_HAND));
    }

    private static void sound(ServerPlayer player, Vec3 center, SoundEvent event, float pitch) {
        player.serverLevel().playSound(null, center.x, center.y, center.z, event, SoundSource.PLAYERS, 0.8f, pitch);
    }

    private static void sound(ServerPlayer player, Vec3 center, SoundEvent event, float volume, float pitch) {
        player.serverLevel().playSound(null, center.x, center.y, center.z, event, SoundSource.PLAYERS, volume, pitch);
    }

    private static final class State {

        private final ResourceKey<Level> dimension;
        private ItemStack stack;
        private boolean attackHeld;
        private int combo;
        private long nextStrike;
        private long nextUse;
        private long guardUntil;
        private long immuneUntil;
        private boolean parryRewarded;
        private boolean parriedFoe;
        private Blade blade;
        private Rift rift;

        private State(ServerPlayer player) {
            dimension = player.level().dimension();
            stack = player.getMainHandItem();
        }

        private boolean hasWeapon(ServerPlayer player) {
            return stack == player.getMainHandItem() && dimension.equals(player.level().dimension()) &&
                    canFight(player);
        }

        private void unbind(ServerPlayer player) {
            if (blade != null) {
                ArkOfHomoNetwork.sendFx(player, FxEvent.BLADE_END, blade.position, Vec3.ZERO, 0);
            }
            stack = null;
            attackHeld = false;
            combo = 0;
            guardUntil = 0;
            blade = null;
        }
    }

    private static final class Blade {

        private final float damage;
        private final boolean empowered;
        private final Set<UUID> hit = new HashSet<>();
        private Vec3 position;
        private long expires;

        private Blade(Vec3 position, float damage, long expires, boolean empowered) {
            this.position = position;
            this.damage = damage;
            this.expires = expires;
            this.empowered = empowered;
        }
    }

    private record Rift(Vec3 start, Vec3 end, float damage, long expires) {}
}
