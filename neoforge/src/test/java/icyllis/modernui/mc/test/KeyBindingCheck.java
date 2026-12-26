package icyllis.modernui.mc.test;

import com.mojang.blaze3d.platform.InputConstants;
import icyllis.modernui.mc.neoforge.MuiForgeApi;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.InputQuirks;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;

/** A queued key press must match even after SDL has processed the modifier release. */
public final class KeyBindingCheck {
    public static void main(String[] args) {
        var api = new MuiForgeApi();
        var binding = new KeyMapping("key.modernui.test", KeyConflictContext.UNIVERSAL,
                KeyModifier.CONTROL_OR_COMMAND, InputConstants.Type.KEYBOARD,
                InputConstants.KEY_K, KeyMapping.Category.MISC);
        int shortcut = InputQuirks.EDIT_SHORTCUT_KEY_MODIFIER;
        check(api, binding, InputConstants.KEY_K, shortcut, true);
        check(api, binding, InputConstants.KEY_K, 0, false);
        check(api, binding, InputConstants.KEY_J, shortcut, false);

        var j = InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_J);
        binding.setKeyModifierAndCode(KeyModifier.CONTROL, j);
        check(api, binding, InputConstants.KEY_K, shortcut, false);
        check(api, binding, InputConstants.KEY_J, InputConstants.MOD_CONTROL, true);
        check(api, binding, InputConstants.KEY_J, InputConstants.MOD_SHIFT, false);
        binding.setKeyModifierAndCode(KeyModifier.SHIFT, j);
        check(api, binding, InputConstants.KEY_J, InputConstants.MOD_SHIFT | InputConstants.MOD_ALT, true);
        check(api, binding, InputConstants.KEY_J, InputConstants.MOD_CONTROL, false);
        binding.setKeyModifierAndCode(KeyModifier.ALT, j);
        check(api, binding, InputConstants.KEY_J, InputConstants.MOD_ALT, true);
        check(api, binding, InputConstants.KEY_J, 0, false);

        binding.setKeyModifierAndCode(KeyModifier.NONE, j);
        check(api, binding, InputConstants.KEY_J, 0, true);
        check(api, binding, InputConstants.KEY_J, shortcut, true);
        binding.setKeyConflictContext(new Context(true));
        check(api, binding, InputConstants.KEY_J, shortcut, false);
        check(api, binding, InputConstants.KEY_J, 0, true);
        binding.setKeyConflictContext(new Context(false));
        check(api, binding, InputConstants.KEY_J, 0, false);
        binding.setKeyConflictContext(KeyConflictContext.UNIVERSAL);
        binding.setKeyModifierAndCode(KeyModifier.NONE, InputConstants.UNKNOWN);
        check(api, binding, InputConstants.UNKNOWN.getValue(), 0, false);
    }

    private record Context(boolean isActive) implements IKeyConflictContext {
        @Override
        public boolean conflicts(IKeyConflictContext other) {
            return other == this;
        }
    }

    private static void check(MuiForgeApi api, KeyMapping binding, int key, int modifiers, boolean expected) {
        var event = new KeyEvent(key, 0, modifiers, false);
        if (api.isKeyBindingMatches(binding, event) != expected) {
            throw new AssertionError("Unexpected match for " + binding.getKeyModifier() + " " +
                    binding.getKey() + " with " + event + " in " + binding.getKeyConflictContext());
        }
    }
}
