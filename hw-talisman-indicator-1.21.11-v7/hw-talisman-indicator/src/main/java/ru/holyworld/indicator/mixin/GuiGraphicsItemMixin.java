package ru.holyworld.indicator.mixin;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.holyworld.indicator.HwTalismanIndicatorClient;

@Mixin(GuiGraphics.class)
public class GuiGraphicsItemMixin {

    @Inject(
        method = "renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
        at = @At("HEAD")
    )
    private void hwIndicator$swapModel(Font font, ItemStack stack, int x, int y, String countText, CallbackInfo ci) {
        HwTalismanIndicatorClient.applyVisualModel(stack);
    }

    @Inject(
        method = "renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
        at = @At("TAIL")
    )
    private void hwIndicator$drawBadge(Font font, ItemStack stack, int x, int y, String countText, CallbackInfo ci) {
        HwTalismanIndicatorClient.Badge badge = HwTalismanIndicatorClient.match(stack);
        if (badge == null) {
            return;
        }

        GuiGraphics self = (GuiGraphics) (Object) this;
        int color = badge.color();

        self.fill(x, y, x + 16, y + 1, color);
        self.fill(x, y + 15, x + 16, y + 16, color);
        self.fill(x, y, x + 1, y + 16, color);
        self.fill(x + 15, y, x + 16, y + 16, color);

        self.pose().pushMatrix();
        self.pose().translate(x + 1.0f, y + 1.0f);
        self.pose().scale(0.55f, 0.55f);
        self.drawString(font, badge.label(), 0, 0, color, true);
        self.pose().popMatrix();
    }
}
