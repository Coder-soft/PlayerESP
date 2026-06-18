package org.codersoft.playeresp.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.codersoft.playeresp.client.PlayerespClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {

    @Inject(method = "isCurrentlyGlowing", at = @At("HEAD"), cancellable = true)
    private void makePlayersGlow(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player) {
            if (player.level().isClientSide()) {
                Player localPlayer = Minecraft.getInstance().player;

                if (localPlayer != null && player != localPlayer) {
                    if (PlayerespClient.isEspEnabled()) {
                        cir.setReturnValue(true);
                    }
                }
            }
        }
    }

    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void setCustomEspColor(CallbackInfoReturnable<Integer> cir) {
        if ((Object) this instanceof Player player) {
            if (player.level().isClientSide() && PlayerespClient.isEspEnabled()) {
                Player localPlayer = Minecraft.getInstance().player;
                if (localPlayer != null && player != localPlayer) {
                    cir.setReturnValue(0xFF0000);
                }
            }
        }
    }
}
