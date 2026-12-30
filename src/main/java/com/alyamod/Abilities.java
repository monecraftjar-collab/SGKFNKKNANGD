package com.alyamod;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.dragon.EnderDragonPart;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Abilities {
    public static final String[] NAMES = {"Признание дружбы", "Исцеление любви", "Исчезновение любви",
        "Искренность", "Агрессия", "Сопротивление недолюбви"};
    private static final int[] COOLDOWN = {0, 0, 0, 0, 0, 0};
    private static final Identifier BONUS = Identifier.of("alyamod", "sincerity");
    public static final Set<MobEntity> friends = new HashSet<>();
    private static final Map<String, Integer> ready = new HashMap<>();
    private static final Map<UUID, Integer> bonusEnd = new HashMap<>();

    public static void join(ServerPlayerEntity p) {
        int now = p.server.getTicks();
        for (int i = 0; i < 6; i++) {
            int left = ready.getOrDefault(p.getUuid() + ":" + i, 0) - now;
            ServerPlayNetworking.send(p, new Net.Cooldown(i, Math.max(0, left)));
        }
    }

    public static void effects(ServerPlayerEntity p) {
        ServerWorld w = p.getServerWorld();
        w.spawnParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.2, p.getZ(), 20, 0.6, 0.6, 0.6, 0);
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 1f, 1.4f);
    }

    public static void use(ServerPlayerEntity p, int a) {
        if (a < 0 || a >= 6 || !AlyaMod.has(p) || !p.isAlive() || p.isSpectator()) return;
        int now = p.server.getTicks();
        String key = p.getUuid() + ":" + a;
        if (now < ready.getOrDefault(key, 0)) return;
        LivingEntity target = null;
        if (a == 0 || a == 2 || a == 3) {
            target = look(p, 40);
            if (target == null || (a == 0 && !(target instanceof MobEntity))) {
                p.sendMessage(Text.literal("Посмотри на цель"), true);
                return;
            }
        }
        switch (a) {
            case 0 -> {
                MobEntity m = (MobEntity) target;
                m.setAttached(AlyaMod.FRIEND, p.getUuid());
                m.setPersistent();
                friends.add(m);
                calm(m, p);
                p.getServerWorld().spawnParticles(ParticleTypes.HEART, m.getX(), m.getY() + m.getHeight(), m.getZ(), 15, 0.5, 0.4, 0.5, 0);
            }
            case 1 -> p.setHealth(p.getMaxHealth());
            case 2 -> drain(p, target, 250);
            case 3 -> {
                drain(p, target, 50);
                EntityAttributeInstance hp = p.getAttributeInstance(EntityAttributes.MAX_HEALTH);
                hp.removeModifier(BONUS);
                hp.addTemporaryModifier(new EntityAttributeModifier(BONUS, 50, EntityAttributeModifier.Operation.ADD_VALUE));
                p.setHealth(Math.min(p.getMaxHealth(), p.getHealth() + 50));
                bonusEnd.put(p.getUuid(), now + 1200);
            }
            case 4 -> {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 1200, 9));
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 1200, 1));
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 1200, 1));
                if (!p.getInventory().contains(new ItemStack(AlyaMod.LOVE_FOOD)))
                    p.getInventory().offerOrDrop(new ItemStack(AlyaMod.LOVE_FOOD));
            }
            default -> p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 6000, 4));
        }
        ready.put(key, now + COOLDOWN[a]);
        ServerPlayNetworking.send(p, new Net.Cooldown(a, COOLDOWN[a]));
        effects(p);
    }

    private static LivingEntity look(ServerPlayerEntity p, double range) {
        Vec3d from = p.getEyePos(), dir = p.getRotationVec(1);
        Vec3d to = from.add(dir.multiply(range));
        Vec3d wall = p.raycast(range, 1, false).getPos();
        Box box = p.getBoundingBox().stretch(dir.multiply(range)).expand(1);
        EntityHitResult hit = ProjectileUtil.raycast(p, from, to, box,
            e -> (e instanceof LivingEntity || e instanceof EnderDragonPart) && !e.isSpectator(),
            from.squaredDistanceTo(wall) + 1);
        if (hit == null) return null;
        Entity e = hit.getEntity();
        if (e instanceof EnderDragonPart part) return part.owner;
        return (LivingEntity) e;
    }

    // прямое списание HP: броня, эффекты и зачарования не учитываются
    private static void drain(ServerPlayerEntity p, LivingEntity t, float amount) {
        if (!t.isAlive() || t.isInvulnerable() || (t instanceof PlayerEntity other && other.isCreative())) return;
        if (t.getHealth() > amount) {
            t.setHealth(t.getHealth() - amount);
        } else if (t instanceof EnderDragonEntity) {
            t.kill(p.getServerWorld());
        } else {
            t.setHealth(0);
            t.onDeath(p.getDamageSources().playerAttack(p));
        }
    }

    private static void calm(MobEntity m, LivingEntity owner) {
        if (m.getTarget() == owner) m.setTarget(null);
        m.getBrain().forget(MemoryModuleType.ATTACK_TARGET);
        m.getBrain().forget(MemoryModuleType.ANGRY_AT);
        if (m instanceof WardenEntity warden) warden.removeSuspect(owner);
    }

    public static void tick(MinecraftServer server) {
        int now = server.getTicks();
        bonusEnd.entrySet().removeIf(e -> {
            if (now < e.getValue()) return false;
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(e.getKey());
            if (p != null) {
                p.getAttributeInstance(EntityAttributes.MAX_HEALTH).removeModifier(BONUS);
                if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
            }
            return true;
        });
        if (now % 10 != 0) return;
        friends.removeIf(m -> m.isRemoved() || !m.isAlive());
        for (MobEntity m : friends) {
            ServerPlayerEntity owner = server.getPlayerManager().getPlayer(m.getAttached(AlyaMod.FRIEND));
            if (owner == null || owner.getServerWorld() != m.getWorld()) continue;
            calm(m, owner);
            ServerWorld w = owner.getServerWorld();
            LivingEntity enemy = w.getEntitiesByClass(MobEntity.class, owner.getBoundingBox().expand(12),
                    e -> e != m && e instanceof Monster && e.isAlive() && e.getAttached(AlyaMod.FRIEND) == null)
                .stream().min((x, y) -> Double.compare(x.squaredDistanceTo(m), y.squaredDistanceTo(m))).orElse(null);
            if (enemy != null) {
                m.setTarget(enemy);
                m.getNavigation().startMovingTo(enemy, 1.2);
                if (m.distanceTo(enemy) < 2.5 + enemy.getWidth()) enemy.damage(w, w.getDamageSources().mobAttack(m), 4);
            } else if (m.distanceTo(owner) > 6) {
                m.getNavigation().startMovingTo(owner, 1.1);
            }
        }
    }
}
