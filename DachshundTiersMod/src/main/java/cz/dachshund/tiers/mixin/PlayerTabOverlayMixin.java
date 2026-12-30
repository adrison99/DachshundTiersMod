package cz.dachshund.tiers.mixin;

import cz.dachshund.tiers.Config;
import cz.dachshund.tiers.Tags;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerTabOverlay.class)
public class PlayerTabOverlayMixin {
    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
    private void dachshundtiers$tab(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
        if (Config.get().tab) {
            cir.setReturnValue(Tags.decorate(info.getProfile().name(), cir.getReturnValue()));
        }
    }
}
