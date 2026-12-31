package cz.dachshund.tiers.mixin;

import cz.dachshund.tiers.Config;
import cz.dachshund.tiers.Tags;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public class EntityRendererMixin {
    @Inject(method = "getNameTag", at = @At("RETURN"), cancellable = true)
    private void dachshundtiers$nametag(Entity entity, CallbackInfoReturnable<Component> cir) {
        if (Config.get().nametag && entity instanceof Player player && cir.getReturnValue() != null) {
            cir.setReturnValue(Tags.decorate(player.getGameProfile().name(), cir.getReturnValue()));
        }
    }
}
