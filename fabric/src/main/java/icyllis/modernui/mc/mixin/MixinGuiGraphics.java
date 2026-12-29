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

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import icyllis.modernui.mc.IModernGuiGraphics;
import icyllis.modernui.mc.TooltipRenderer;
import icyllis.modernui.mc.UIManager;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Mixin(GuiGraphicsExtractor.class)
public abstract class MixinGuiGraphics implements IModernGuiGraphics {

    // equivalent to Forge
    @Unique
    private ItemStack modernUI_MC$tooltipStack = ItemStack.EMPTY;

    @Unique
    private ItemStack modernUI_MC$deferredTooltipStack = ItemStack.EMPTY;

    @Shadow
    public abstract int guiWidth();

    @Shadow
    public abstract int guiHeight();

    @Shadow
    protected abstract void setTooltipForNextFrameInternal(Font arg, List<ClientTooltipComponent> list, int m, int n,
                                                           ClientTooltipPositioner arg2,
                                                           @Nullable Identifier arg3, boolean replaceExisting,
                                                           int extraSpaceAfterFirstLine);

    @WrapMethod(method = "setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;II)V")
    private void modernUI_MC$itemTooltip(Font font, ItemStack stack, int x, int y, Operation<Void> original) {
        modernUI_MC$itemTooltip(font, stack, DefaultTooltipPositioner.INSTANCE, x, y,
                () -> original.call(font, stack, x, y));
    }

    @WrapMethod(method = "setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;" +
            "Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;II)V")
    private void modernUI_MC$positionedItemTooltip(Font font, ItemStack stack, ClientTooltipPositioner positioner,
                                                  int x, int y, Operation<Void> original) {
        modernUI_MC$itemTooltip(font, stack, positioner, x, y,
                () -> original.call(font, stack, positioner, x, y));
    }

    @Unique
    private void modernUI_MC$itemTooltip(Font font, ItemStack stack, ClientTooltipPositioner positioner,
                                         int x, int y, Runnable original) {
        ItemStack previous = modernUI_MC$tooltipStack;
        modernUI_MC$tooltipStack = stack;
        try {
            if (TooltipRenderer.sTooltip && TooltipRenderer.sLineWrapping_FabricOnly) {
                int[] titleLines = {0};
                var components = modernUI_MC$transformComponents(font,
                        Screen.getTooltipFromItem(Minecraft.getInstance(), stack), stack.getTooltipImage(), x, titleLines);
                setTooltipForNextFrameInternal(font, components, x, y, positioner,
                        stack.get(DataComponents.TOOLTIP_STYLE), false, titleLines[0]);
            } else {
                original.run();
            }
        } finally {
            modernUI_MC$tooltipStack = previous;
        }
    }

    @Inject(method = "setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;" +
            "IILnet/minecraft/resources/Identifier;)V",
            at = @At("HEAD"), cancellable = true)
    private void onRenderTooltip(Font font, List<Component> components, Optional<TooltipComponent> tooltipComponent,
                                 int x, int y, @Nullable Identifier tooltipStyle, CallbackInfo ci) {
        if (TooltipRenderer.sTooltip && TooltipRenderer.sLineWrapping_FabricOnly) {
            if (!components.isEmpty()) {
                var transformedComponents = modernUI_MC$transformComponents(
                        font, components, tooltipComponent, x, null
                );
                setTooltipForNextFrameInternal(font, transformedComponents,
                        x, y, DefaultTooltipPositioner.INSTANCE, tooltipStyle, false, 0);
                ci.cancel();
            }
        }
    }

    // equivalent to Forge
    @Unique
    private List<ClientTooltipComponent> modernUI_MC$transformComponents(
            Font font, List<Component> components, Optional<TooltipComponent> tooltipComponent,
            int x, @Nullable int[] titleLines) {
        List<ClientTooltipComponent> result = new ArrayList<>(components.size() + 1);

        int screenWidth = guiWidth();
        int tooltipWidth = 0;
        int[] widths = new int[components.size()];
        for (int i = 0; i < components.size(); i++) {
            widths[i] = font.width(components.get(i));
            tooltipWidth = Math.max(tooltipWidth, widths[i]);
        }

        int tooltipX = x + TooltipRenderer.TOOLTIP_SPACE;
        if (tooltipX + tooltipWidth + TooltipRenderer.H_BORDER > screenWidth) {
            tooltipX = x - TooltipRenderer.TOOLTIP_SPACE - TooltipRenderer.H_BORDER - tooltipWidth;
            if (tooltipX < TooltipRenderer.H_BORDER) {
                if (x > screenWidth / 2)
                    tooltipWidth = x - TooltipRenderer.TOOLTIP_SPACE - TooltipRenderer.H_BORDER * 2;
                else
                    tooltipWidth = screenWidth - TooltipRenderer.TOOLTIP_SPACE - TooltipRenderer.H_BORDER - x;
            }
        }

        for (int i = 0; i < components.size(); i++) {
            var component = components.get(i);
            // Translated text and siblings may contain line breaks even when the text fits.
            if (widths[i] > tooltipWidth || component.visit(
                    text -> text.indexOf('\n') >= 0 ? FormattedText.STOP_ITERATION : Optional.empty(),
                    Unit.INSTANCE).isPresent()) {
                for (var line : font.split(component, tooltipWidth)) {
                    result.add(ClientTooltipComponent.create(line));
                }
            } else {
                result.add(ClientTooltipComponent.create(component.getVisualOrderText()));
            }
            if (i == 0 && titleLines != null) {
                titleLines[0] = result.size();
            }
            if (i == 0 && tooltipComponent.isPresent()) {
                result.add(ClientTooltipComponent.create(tooltipComponent.get()));
            }
        }

        return result;
    }

    @Inject(method = "setTooltipForNextFrameInternal(Lnet/minecraft/client/gui/Font;Ljava/util/List;" +
            "IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;" +
            "Lnet/minecraft/resources/Identifier;ZI)V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;" +
                    "deferredTooltip:Ljava/lang/Runnable;",
                    opcode = Opcodes.PUTFIELD))
    private void onRenderTooltipInternal(Font arg, List<ClientTooltipComponent> list, int m, int n,
                                         ClientTooltipPositioner arg2,
                                         @Nullable Identifier arg3, boolean replaceExisting,
                                         int extraSpaceAfterFirstLine, CallbackInfo ci) {
        modernUI_MC$deferredTooltipStack = modernUI_MC$tooltipStack;
    }

    @Inject(method = "tooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;" +
            "IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;" +
            "Lnet/minecraft/resources/Identifier;I)V", at = @At("HEAD"), cancellable = true)
    private void onRenderTooltip(Font font, List<ClientTooltipComponent> components,
                                 int x, int y, ClientTooltipPositioner positioner,
                                 @Nullable Identifier tooltipStyle, int extraSpaceAfterFirstLine,
                                 CallbackInfo ci) {
        ItemStack capturedTooltipStack = modernUI_MC$deferredTooltipStack;
        modernUI_MC$deferredTooltipStack = ItemStack.EMPTY;
        if (TooltipRenderer.sTooltip) {
            if (!components.isEmpty()) {
                UIManager.getInstance().drawExtTooltip(capturedTooltipStack,
                        (GuiGraphicsExtractor) (Object) this,
                        components, x, y, font,
                        guiWidth(), guiHeight(), positioner, tooltipStyle, extraSpaceAfterFirstLine);
                ci.cancel();
            }
        }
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
