package icyllis.modernui.mc.fabric;

import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public final class OneConfigModMenuCompatCheck {
    public static void main(String[] args) throws Exception {
        if (OneConfigModMenuCompat.adapt(null) != null) throw new AssertionError("Missing resource");
        byte[] probe = fixture();
        if (!Arrays.equals(probe, adapt(probe))) throw new AssertionError("Rewrote an unknown shim");
        check(OneConfigModMenuCompat.remap(probe));
        for (String file : args) {
            byte[] jar = Files.readAllBytes(Path.of(file));
            byte[] mapped = adapt(jar);
            if (Arrays.equals(jar, mapped)) throw new AssertionError(file);
            check(mapped);
            if (!Arrays.equals(mapped, adapt(mapped))) throw new AssertionError("Remapped twice");
        }
    }

    private static byte[] adapt(byte[] bytes) throws Exception {
        try (var stream = OneConfigModMenuCompat.adapt(new ByteArrayInputStream(bytes))) {
            return stream.readAllBytes();
        }
    }

    private static byte[] fixture() throws Exception {
        var writer = new ClassWriter(0);
        writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, "Menu", null, "java/lang/Object", null);
        String screen = "net/minecraft/client/gui/screens/Screen";
        String chat = "net/minecraft/network/chat/";
        var method = writer.visitMethod(Opcodes.ACC_STATIC, "open", "(L" + screen + ";)V", null, null);
        method.visitCode();
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitMethodInsn(Opcodes.INVOKEVIRTUAL, screen, "getTitle", "()L" + chat + "Component;", false);
        method.visitInsn(Opcodes.POP);
        method.visitLdcInsn("menu");
        method.visitMethodInsn(Opcodes.INVOKESTATIC, chat + "Component", "literal",
                "(Ljava/lang/String;)L" + chat + "MutableComponent;", true);
        method.visitInsn(Opcodes.POP);
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(1, 1);
        method.visitEnd();
        writer.visitEnd();

        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("Menu.class"));
            zip.write(writer.toByteArray());
            zip.putNextEntry(new ZipEntry("menu.txt"));
            zip.write(42);
        }
        return bytes.toByteArray();
    }

    private static void check(byte[] bytes) throws Exception {
        var classes = new StringBuilder();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.getName().endsWith(".class")) {
                    classes.append(new String(zip.readAllBytes(), StandardCharsets.ISO_8859_1));
                } else if (entry.getName().equals("menu.txt") && (zip.read() != 42 || zip.read() != -1)) {
                    throw new AssertionError("Changed resource");
                }
            }
        }
        String code = classes.toString();
        for (String symbol : new String[]{"net/minecraft/class_437", "net/minecraft/class_2561",
                "net/minecraft/class_5250", "method_25440", "method_43470"}) {
            if (!code.contains(symbol)) throw new AssertionError("Missing " + symbol);
        }
        if (code.contains("net/minecraft/client/") || code.contains("net/minecraft/network/")) {
            throw new AssertionError("Unmapped Minecraft class");
        }
    }
}
