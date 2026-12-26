package ru.holyworld.indicator.mixin;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.holyworld.indicator.HwTalismanIndicatorClient;

@Mixin(ItemStack.class)
public class ItemStackGlintMixin {

    @Inject(method = "hasFoil()Z", at = @At("HEAD"), cancellable = true)
    private void hwIndicator$forceFoilInHands(CallbackInfoReturnable<Boolean> cir) {
        ItemStack self = (ItemStack) (Object) this;
        HwTalismanIndicatorClient.applyVisualModel(self);
        if (HwTalismanIndicatorClient.match(self) != null) {
            cir.setReturnValue(true);
        }
    }
}
