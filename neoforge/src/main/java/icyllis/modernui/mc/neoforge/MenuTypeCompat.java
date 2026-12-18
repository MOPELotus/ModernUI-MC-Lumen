/*
 * Modern UI.
 * Copyright (C) 2019-2024 BloCamLimb. All rights reserved.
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

package icyllis.modernui.mc.neoforge;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

/** Adapts the menu supplier rename without linking either optional interface. */
final class MenuTypeCompat {
    @FunctionalInterface
    interface Factory<T extends AbstractContainerMenu> {
        T create(int windowId, Inventory inventory, RegistryFriendlyByteBuf data);
    }

    private MenuTypeCompat() {}

    @SuppressWarnings("unchecked")
    static <T extends AbstractContainerMenu> MenuType<T> create(Factory<T> factory) {
        ClassLoader loader = MenuTypeCompat.class.getClassLoader();
        try {
            Class<?> supplier;
            try {
                supplier = Class.forName("net.neoforged.neoforge.network.ExtendedMenuSupplier", false, loader);
            } catch (ClassNotFoundException absentNewSupplier) {
                supplier = Class.forName("net.neoforged.neoforge.network.IContainerFactory", false, loader);
            }
            Object adapter = adaptFactory(supplier, factory);
            return (MenuType<T>) IMenuTypeExtension.class.getMethod("create", supplier).invoke(null, adapter);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtime) throw runtime;
            if (cause instanceof Error error) throw error;
            throw new IllegalStateException("NeoForge menu type creation failed", cause);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot register NeoForge menu supplier compatibility", e);
        }
    }
    static <T extends AbstractContainerMenu> Object adaptFactory(Class<?> supplier, Factory<T> factory) {
        return Proxy.newProxyInstance(MenuTypeCompat.class.getClassLoader(), new Class<?>[]{supplier}, (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                return switch (method.getName()) {
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "ModernUI menu supplier";
                    default -> throw new IllegalStateException("Unexpected Object method: " + method);
                };
            }
            if (method.getName().equals("create") && (method.getParameterCount() == 2 || method.getParameterCount() == 3)) {
                return factory.create((Integer) args[0], (Inventory) args[1],
                        args.length == 3 ? (RegistryFriendlyByteBuf) args[2] : null);
            }
            throw new IllegalStateException("Unsupported NeoForge menu supplier method: " + method);
        });
    }
}
