package com.alyamod;

import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;
import net.minecraft.world.World;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import com.mojang.serialization.Codec;
import java.util.UUID;
import java.util.function.Function;
import net.fabricmc.api.ModInitializer;

public class AlyaMod implements ModInitializer {
    public static final AttachmentType<Boolean> POWER = AttachmentRegistry.create(Identifier.of("alyamod", "power"),
        b -> b.persistent(Codec.BOOL).copyOnDeath());
    public static final AttachmentType<UUID> FRIEND = AttachmentRegistry.create(Identifier.of("alyamod", "friend"),
        b -> b.persistent(Uuids.CODEC));
    public static Item LOVE_FOOD;

    @Override
    public void onInitialize() {
        item("alya_heart", s -> new HeartItem(s.maxCount(1)));
        LOVE_FOOD = item("love_food", s -> new LoveFoodItem(s.maxCount(1).food(
            new FoodComponent.Builder().nutrition(20).saturationModifier(1f).alwaysEdible().build())));

        PayloadTypeRegistry.playC2S().register(Net.Use.ID, Net.Use.CODEC);
        PayloadTypeRegistry.playS2C().register(Net.Cooldown.ID, Net.Cooldown.CODEC);
        PayloadTypeRegistry.playS2C().register(Net.Power.ID, Net.Power.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Net.Use.ID, (msg, ctx) -> Abilities.use(ctx.player(), msg.ability()));

        ServerPlayConnectionEvents.JOIN.register((h, sender, server) -> {
            Abilities.join(h.player);
            for (ServerPlayerEntity other : server.getPlayerManager().getPlayerList()) {
                if (other != h.player && has(other)) sender.sendPacket(new Net.Power(other.getUuid()));
                if (has(h.player)) ServerPlayNetworking.send(other, new Net.Power(h.player.getUuid()));
            }
            if (has(h.player)) sender.sendPacket(new Net.Power(h.player.getUuid()));
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((old, p, alive) -> Abilities.join(p));
        ServerEntityEvents.ENTITY_LOAD.register((e, world) -> {
            if (e instanceof MobEntity m && m.getAttached(FRIEND) != null) Abilities.friends.add(m);
        });
        ServerTickEvents.END_SERVER_TICK.register(Abilities::tick);
        // друзья не могут ранить хозяина
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
            !(source.getAttacker() instanceof MobEntity m && entity.getUuid().equals(m.getAttached(FRIEND))));
    }

    public static boolean has(PlayerEntity p) { return Boolean.TRUE.equals(p.getAttached(POWER)); }

    private static Item item(String name, Function<Item.Settings, Item> make) {
        RegistryKey<Item> k = RegistryKey.of(RegistryKeys.ITEM, Identifier.of("alyamod", name));
        Item i = Registry.register(Registries.ITEM, k, make.apply(new Item.Settings().registryKey(k)));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(e -> e.add(i));
        return i;
    }

    static class LoveFoodItem extends Item {
        LoveFoodItem(Settings s) { super(s); }
        @Override
        public net.minecraft.item.ItemStack finishUsing(net.minecraft.item.ItemStack stack, World world, net.minecraft.entity.LivingEntity user) {
            net.minecraft.item.ItemStack keep = stack.copy();
            super.finishUsing(stack, world, user);
            return keep;
        }
    }

    static class HeartItem extends Item {
        HeartItem(Settings s) { super(s); }
        @Override
        public ActionResult use(World world, PlayerEntity user, Hand hand) {
            if (!(user instanceof ServerPlayerEntity p)) return ActionResult.SUCCESS;
            if (has(p)) return ActionResult.FAIL;
            p.setAttached(POWER, true);
            user.getStackInHand(hand).decrement(1);
            for (ServerPlayerEntity other : p.server.getPlayerManager().getPlayerList())
                ServerPlayNetworking.send(other, new Net.Power(p.getUuid()));
            Abilities.effects(p);
            return ActionResult.SUCCESS;
        }
    }
}
