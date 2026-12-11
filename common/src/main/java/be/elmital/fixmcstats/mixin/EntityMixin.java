package be.elmital.fixmcstats.mixin;

import be.elmital.fixmcstats.Configs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class EntityMixin {
    @Shadow public double fallDistance;

    // Fix https://bugs.mojang.com/browse/MC-121541 fix for cobweb(landing + falling through) and snow powder(falling through)
    @Inject(method = "makeStuckInBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;resetFallDistance()V"))
    private void onLanding(BlockState blockState, Vec3 speedMultiplier, CallbackInfo ci) {
        if (Configs.DISTANCE_FALLEN_ON_LANDING_FIX.isActive() && fallDistance > 0.0 && (Object) this instanceof ServerPlayer player)
            player.awardStat(Stats.FALL_ONE_CM, (int)Math.round(fallDistance * 100.0));
    }
}
