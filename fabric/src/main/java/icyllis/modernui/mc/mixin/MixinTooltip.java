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

import icyllis.modernui.mc.IModernTooltip;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

@Mixin(Tooltip.class)
public class MixinTooltip implements IModernTooltip {
    @Unique
    private ItemStack modernUI_MC$tooltipStack = ItemStack.EMPTY;

    @Inject(method = "createForItem(Ljava/util/List;Lnet/minecraft/network/chat/Component;" +
            "Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/client/gui/components/Tooltip;",
            at = @At("RETURN"), require = 1)
    private static void modernUI_MC$captureItem(List<Component> lines, @Nullable Component narration,
                                               ItemStack stack, CallbackInfoReturnable<Tooltip> cir) {
        ((IModernTooltip) cir.getReturnValue()).modernUI_MC$setTooltipStack(stack);
    }

    @Nonnull
    @Override
    public ItemStack modernUI_MC$getTooltipStack() {
        return modernUI_MC$tooltipStack;
    }

    @Override
    public void modernUI_MC$setTooltipStack(@Nonnull ItemStack stack) {
        modernUI_MC$tooltipStack = stack;
    }
}
