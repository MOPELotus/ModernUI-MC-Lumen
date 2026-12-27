package icyllis.modernui.mc.test;

import icyllis.arc3d.core.ImageInfo;
import icyllis.modernui.graphics.Image;
import icyllis.modernui.mc.ImageStore;

import java.lang.ref.WeakReference;
import java.util.Map;

/** Simulate a drawable retaining its icon across two resource reloads. */
public final class ImageStoreCheck {
    public static void main(String[] args) throws ReflectiveOperationException {
        var store = ImageStore.getInstance();
        var field = ImageStore.class.getDeclaredField("mImages");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var cache = (Map<?, WeakReference<Image>>) field.get(store);

        Image first = icon(72);
        Image second = icon(144);
        Image current = icon(216);
        try {
            cache.put(null, new WeakReference<>(first));
            store.clear();
            if (!cache.isEmpty() || first.isClosed() || first.getWidth() != 72) {
                throw new AssertionError("Reload invalidated an icon still in use or retained a stale lookup");
            }
            cache.put(null, new WeakReference<>(second));
            store.clear();
            cache.put(null, new WeakReference<>(current));
            if (first.getWidth() != 72 || second.getWidth() != 144 || current.getWidth() != 216) {
                throw new AssertionError("Image generations were mixed");
            }
            store.close();
            store.close();
            if (!cache.isEmpty() || !first.isClosed() || !second.isClosed() || !current.isClosed()) {
                throw new AssertionError("Shutdown did not release all live images");
            }
        } finally {
            first.close();
            second.close();
            current.close();
        }
    }

    private static Image icon(int width) throws ReflectiveOperationException {
        var ctor = Image.class.getDeclaredConstructor(icyllis.arc3d.sketch.Image.class);
        ctor.setAccessible(true);
        return ctor.newInstance(new icyllis.arc3d.sketch.Image(ImageInfo.makeUnknown(width, 72)) {
            @Override
            protected void deallocate() {
            }
        });
    }
}
