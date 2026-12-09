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

import icyllis.modernui.mc.MuiModApi;
import net.minecraft.client.gui.components.MultilineTextField;
import net.minecraft.client.gui.components.Whence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Preserves grapheme-safe book editing after TextFieldHelper was replaced in 26.4. */
@Mixin(MultilineTextField.class)
public class MixinTextFieldHelper {

    @Shadow
    private String value;

    @Shadow
    private int cursor;

    @Redirect(method = "keyPressed", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/gui/components/MultilineTextField;seekCursor" +
                    "(Lnet/minecraft/client/gui/components/Whence;I)V"))
    private void onMoveCursor(MultilineTextField field, Whence whence, int offset) {
        // Absolute positions, word boundaries and line navigation remain vanilla.
        if (whence == Whence.RELATIVE && (offset == -1 || offset == 1)) {
            offset = MuiModApi.offsetByGrapheme(value, cursor, offset) - cursor;
        }
        field.seekCursor(whence, offset);
    }

    @ModifyArg(method = "keyPressed", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/gui/components/MultilineTextField;deleteText(I)V"), index = 0)
    private int onRemoveCharsFromCursor(int offset) {
        // deleteText keeps its own selection handling; only single-character keys change.
        return offset == -1 || offset == 1
                ? MuiModApi.offsetByGrapheme(value, cursor, offset) - cursor : offset;
    }
}
