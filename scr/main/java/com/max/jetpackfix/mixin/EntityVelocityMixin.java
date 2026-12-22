package com.max.jetpackfix.mixin;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityVelocityMixin {

    @Inject(method = "setVelocityClient", at = @At("HEAD"), cancellable = true)
    private void jetpackfix$preventDownwardSlam(double x, double y, double z, CallbackInfo ci) {
        if (!((Object) this instanceof ClientPlayerEntity player)) {
            return;
        }

        if (player.isOnGround() || player.isFallFlying()) {
            return;
        }

        Vec3d current = player.getVelocity();

        // When hovering or ascending, ignore server desync packets that slam Y velocity downward
        if (current.y > -0.25 && y < -0.1 && y < current.y - 0.15) {
            player.setVelocity(x, current.y, z);
            ci.cancel();
        }
    }
}
