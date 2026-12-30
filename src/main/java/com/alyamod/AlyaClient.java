package com.alyamod;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.sound.SoundEvents;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import org.lwjgl.glfw.GLFW;

public class AlyaClient implements ClientModInitializer {
    public static final Set<UUID> POWERED = new HashSet<>();
    private final int[] cooldown = new int[6];
    private int selected;

    private static KeyBinding key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding("key.alyamod." + name, InputUtil.Type.KEYSYM, code, "category.alyamod"));
    }

    @Override
    public void onInitializeClient() {
        KeyBinding next = key("next", GLFW.GLFW_KEY_Z), use = key("use", GLFW.GLFW_KEY_X);
        ClientPlayNetworking.registerGlobalReceiver(Net.Power.ID, (msg, ctx) -> POWERED.add(msg.player()));
        ClientPlayNetworking.registerGlobalReceiver(Net.Cooldown.ID, (msg, ctx) -> cooldown[msg.ability()] = msg.ticks());
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> POWERED.clear());
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            for (int i = 0; i < 6; i++) if (cooldown[i] > 0) cooldown[i]--;
            boolean on = mc.player != null && POWERED.contains(mc.player.getUuid());
            while (next.wasPressed()) if (on) {
                selected = (selected + 1) % 6;
                mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.8f));
                mc.world.addParticle(net.minecraft.particle.ParticleTypes.HEART, mc.player.getX(), mc.player.getY() + 2.2, mc.player.getZ(), 0, 0, 0);
            }
            while (use.wasPressed()) if (on) ClientPlayNetworking.send(new Net.Use(selected));
        });
        HudRenderCallback.EVENT.register((ctx, tick) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player == null || mc.options.hudHidden || !POWERED.contains(mc.player.getUuid())) return;
            int y = ctx.getScaledWindowHeight() - 40;
            String cd = cooldown[selected] > 0 ? (cooldown[selected] + 19) / 20 + " с" : "готово";
            ctx.drawTextWithShadow(mc.textRenderer, "❤ " + Abilities.NAMES[selected], 6, y, 0xFF77AA);
            ctx.drawTextWithShadow(mc.textRenderer, cd + "  [Z] сменить  [X] применить", 6, y + 12, 0xFFFFFF);
        });
    }
}
