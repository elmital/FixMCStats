package be.elmital.fixmcstats.mixin;

import be.elmital.fixmcstats.Configs;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// Fix https://bugs.mojang.com/browse/MC/issues/MC-312871
@Mixin(LoomMenu.class)
public class LoomMenuMixin {

    @ModifyArg(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/LoomMenu;addSlot(Lnet/minecraft/world/inventory/Slot;)Lnet/minecraft/world/inventory/Slot;", ordinal = 3))
    private Slot fixmcstats$modifyResultSlot(Slot old, @Local(ordinal = 0, argsOnly = true) Inventory inventory) {
        if (!Configs.LOOM_CARTOGRAPHY_CRAFT_STAT_FIX.isActive()) {
            return old;
        }
        return new Slot(old.container, old.getContainerSlot(), old.x, old.y, old.getSection()) {
            @Override
            public void onQuickCraft(ItemStack stack, int amount) {
                stack.onCraftedBy(inventory.player, amount);
            }

            @Override
            public boolean mayPlace(ItemStack itemStack) {
                return false;
            }

            @Override
            public void onTake(Player player, ItemStack carried) {
                carried.onCraftedBy(player, carried.getCount());
                old.onTake(player, carried);
            }
        };
    }
}
