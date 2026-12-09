/*
 * Modern UI.
 * Copyright (C) 2019-2023 BloCamLimb. All rights reserved.
 *
 * Modern UI is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * Modern UI is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with Modern UI. If not, see <https://www.gnu.org/licenses/>.
 */

package icyllis.modernui.mc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import icyllis.modernui.mc.IModernGuiGraphics;
import icyllis.modernui.mc.IModernTooltip;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetTooltipHolder;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;

@Mixin(WidgetTooltipHolder.class)
public class MixinWidgetTooltipHolder {
    @Shadow private Tooltip tooltip;

    @WrapOperation(method = "refreshTooltipForNextRenderPass", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/gui/GuiGraphicsExtractor;setTooltipForNextFrame" +
            "(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;" +
            "Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;" +
            "IIZLnet/minecraft/resources/Identifier;I)V"), require = 1)
    private void modernUI_MC$submitTooltip(GuiGraphicsExtractor graphics, Font font,
                                          List<FormattedCharSequence> lines, Optional<TooltipComponent> component,
                                          ClientTooltipPositioner positioner, int x, int y, boolean replaceExisting,
                                          @Nullable Identifier style, int linesBeforeExtraSpace, Operation<Void> original) {
        IModernGuiGraphics context = (IModernGuiGraphics) graphics;
        ItemStack previous = context.modernUI_MC$getTooltipStack();
        context.modernUI_MC$setTooltipStack(((IModernTooltip) tooltip).modernUI_MC$getTooltipStack());
        try {
            original.call(graphics, font, lines, component, positioner, x, y,
                    replaceExisting, style, linesBeforeExtraSpace);
        } finally {
            context.modernUI_MC$setTooltipStack(previous);
        }
    }
}
