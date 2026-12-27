package icyllis.modernui.mc.fabric;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** The optional API shim inside OneConfig 1.11.0 was packaged with Mojang names. */
public final class OneConfigModMenuCompat {
    private static final String SHIM = "b842ace82f950a0a556dab1cabdc4127e265af619ac89bd84a2d61d23947f16e";
    private static final String SCREEN = "net/minecraft/client/gui/screens/Screen";
    private static final String COMPONENT = "net/minecraft/network/chat/Component";
    private static final String MUTABLE = "net/minecraft/network/chat/MutableComponent";

    private OneConfigModMenuCompat() {}

    static boolean applies() {
        var loader = FabricLoader.getInstance();
        return !loader.isModLoaded("modmenu") &&
                loader.getModContainer("oneconfig").map(mod ->
                        mod.getMetadata().getVersion().getFriendlyString().equals("1.11.0")).orElse(false) &&
                loader.getModContainer("minecraft").map(mod ->
                        mod.getMetadata().getVersion().getFriendlyString().equals("1.21.10")).orElse(false) &&
                loader.getMappingResolver().getCurrentRuntimeNamespace().equals("intermediary");
    }

    public static InputStream adapt(InputStream resource) throws IOException {
        if (resource == null) return null;
        byte[] bytes;
        try (resource) {
            bytes = resource.readAllBytes();
        }
        try {
            if (!SHIM.equals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)))) {
                return new ByteArrayInputStream(bytes);
            }
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
        return new ByteArrayInputStream(remap(bytes));
    }

    static byte[] remap(byte[] bytes) throws IOException {
        var names = new SimpleRemapper(Map.of(
                SCREEN, "net/minecraft/class_437",
                COMPONENT, "net/minecraft/class_2561",
                MUTABLE, "net/minecraft/class_5250",
                SCREEN + ".getTitle()L" + COMPONENT + ";", "method_25440",
                COMPONENT + ".literal(Ljava/lang/String;)L" + MUTABLE + ";", "method_43470"));
        var output = new ByteArrayOutputStream(bytes.length);
        try (var in = new ZipInputStream(new ByteArrayInputStream(bytes));
             var out = new ZipOutputStream(output)) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                var target = new ZipEntry(entry.getName());
                target.setTime(entry.getTime());
                out.putNextEntry(target);
                if (entry.getName().endsWith(".class")) {
                    var writer = new ClassWriter(0);
                    new ClassReader(in.readAllBytes()).accept(new ClassRemapper(writer, names), 0);
                    out.write(writer.toByteArray());
                } else {
                    in.transferTo(out);
                }
                out.closeEntry();
            }
        }
        return output.toByteArray();
    }
}
