import icyllis.modernui.graphics.Bitmap;

/** Exercises Core's bitmap-to-bitmap overloads after the real Mixin transformation. */
public final class ActualBitmapCopyCheck {
    public static void main(String[] args) {
        copy(8, 7, 2, 3, 6, 4, 0, 0);
        copy(2, 3, 8, 7, 0, 0, 6, 4);
        copy(8, 4, 3, 7, 6, 1, 1, 4);
        copy(2, 3, 8, 7, 0, 0, 0, 0);
        try (var small = Bitmap.createBitmap(2, 3, Bitmap.Format.RGBA_8888);
             var large = Bitmap.createBitmap(8, 7, Bitmap.Format.RGBA_8888)) {
            reject(() -> large.setPixels(small, 1, 0, 0, 0, 2, 3));
            reject(() -> large.setPixels(small, 0, 1, 0, 0, 2, 3));
            reject(() -> small.setPixels(large, 0, 0, 1, 0, 2, 3));
            reject(() -> small.setPixels(large, 0, 0, 0, 1, 2, 3));
            reject(() -> small.setPixels(large, -1, 0, 0, 0, 2, 3));
            reject(() -> small.setPixels(large, 0, 0, 0, -1, 2, 3));
            reject(() -> small.setPixels(large, Integer.MAX_VALUE, 0, 0, 0, 2, 3));
            reject(() -> small.setPixels(large, 0, 0, 0, Integer.MAX_VALUE, 2, 3));
            reject(() -> large.getPixels(small, 1, 0, 1, 0, Integer.MAX_VALUE, 1));
            reject(() -> large.getPixels(small, 0, 1, 0, 1, 1, Integer.MAX_VALUE));
            small.setPixels(large, 8, 0, 2, 0, 0, 3);
            small.setPixels(large, 0, 7, 0, 3, 2, 0);
        }
    }

    private static void copy(int sw, int sh, int dw, int dh, int sx, int sy, int dx, int dy) {
        try (var src = Bitmap.createBitmap(sw, sh, Bitmap.Format.RGBA_8888);
             var dst = Bitmap.createBitmap(dw, dh, Bitmap.Format.RGBA_8888);
             var reference = Bitmap.createBitmap(dw, dh, Bitmap.Format.RGBA_8888)) {
            int[] colors = new int[sw * sh];
            for (int i = 0; i < colors.length; i++) colors[i] = 0xFF123400 + i;
            src.setPixels(colors, 0, sw, 0, 0, sw, sh);
            src.setImmutable();
            dst.setPixels(src, sx, sy, dx, dy, 2, 3);
            src.getPixels(reference, dx, dy, sx, sy, 2, 3);
            for (int y = 0; y < dh; y++) {
                for (int x = 0; x < dw; x++) {
                    int expected = x >= dx && x < dx + 2 && y >= dy && y < dy + 3
                            ? colors[(sy + y - dy) * sw + sx + x - dx] : 0;
                    if (dst.getPixelARGB(x, y) != expected || reference.getPixelARGB(x, y) != expected) {
                        throw new AssertionError("Incorrect copy at " + x + "," + y);
                    }
                }
            }
        }
    }

    private static void reject(Runnable copy) {
        try {
            copy.run();
            throw new AssertionError("Out-of-bounds copy accepted");
        } catch (IllegalArgumentException expected) {
            // Core rejects invalid rectangles before copying any pixels.
        }
    }
}
