package com.alyamod.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import com.alyamod.AlyaMod;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MobEntity.class)
public class FriendMixin {
    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void alyamod$friend(LivingEntity target, CallbackInfo ci) {
        MobEntity self = (MobEntity) (Object) this;
        if (target != null && target.getUuid().equals(self.getAttached(AlyaMod.FRIEND))) ci.cancel();
    }
}
