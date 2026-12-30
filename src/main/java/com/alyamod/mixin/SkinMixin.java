package com.alyamod.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import com.alyamod.AlyaClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
public class SkinMixin {
    @Inject(method = "getSkinTextures", at = @At("RETURN"), cancellable = true)
    private void alyamod$skin(CallbackInfoReturnable<SkinTextures> cir) {
        if (!AlyaClient.POWERED.contains(((Entity) (Object) this).getUuid())) return;
        Identifier skin = Identifier.of("alyamod", "textures/entity/alya.png");
        if (MinecraftClient.getInstance().getResourceManager().getResource(skin).isEmpty()) return;
        SkinTextures old = cir.getReturnValue();
        cir.setReturnValue(new SkinTextures(skin, null, old.capeTexture(), old.elytraTexture(), SkinTextures.Model.SLIM, true));
    }
}
