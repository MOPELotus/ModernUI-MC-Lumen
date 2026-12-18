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

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.ICancellableEvent;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.function.BooleanSupplier;

/** Keeps optional NeoForge GUI/HUD event types out of subscriber method signatures. */
final class HudLayerEventCompat {
    private static final Identifier CROSSHAIR = Identifier.withDefaultNamespace("crosshair");

    private HudLayerEventCompat() {}

    static void register(IEventBus bus, BooleanSupplier uiOpen) {
        Class<? extends Event> eventClass;
        ClassLoader loader = HudLayerEventCompat.class.getClassLoader();
        try {
            try {
                eventClass = Class.forName("net.neoforged.neoforge.client.event.RenderHudLayerEvent$Pre", false, loader)
                        .asSubclass(Event.class);
            } catch (ClassNotFoundException absentNewEvent) {
                eventClass = Class.forName("net.neoforged.neoforge.client.event.RenderGuiLayerEvent$Pre", false, loader)
                        .asSubclass(Event.class);
            }
            if (!ICancellableEvent.class.isAssignableFrom(eventClass)) {
                throw new IllegalStateException("NeoForge HUD pre-event must support cancellation");
            }
            MethodHandle name = MethodHandles.publicLookup().unreflect(eventClass.getMethod("getName"))
                    .asType(MethodType.methodType(Identifier.class, Event.class));
            bus.addListener(EventPriority.NORMAL, false, eventClass, event -> cancelCrosshair(event, name, uiOpen));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot register NeoForge HUD layer compatibility", e);
        }
    }

    private static void cancelCrosshair(Event event, MethodHandle name, BooleanSupplier uiOpen) {
        if (!uiOpen.getAsBoolean()) return;
        try {
            if (CROSSHAIR.equals((Identifier) name.invokeExact(event))) {
                ((ICancellableEvent) event).setCanceled(true);
            }
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException("Cannot read NeoForge HUD layer identifier", e);
        }
    }
}
