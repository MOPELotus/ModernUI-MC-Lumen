package icyllis.modernui.mc.ui;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public final class DashboardChangelogCheck {
    public static void main(String[] args) throws IOException {
        for (Locale locale : new Locale[]{Locale.ENGLISH, Locale.SIMPLIFIED_CHINESE,
                Locale.TRADITIONAL_CHINESE, Locale.JAPANESE}) {
            String file = DashboardChangelog.fileName(locale);
            if (!file.equals(locale.getLanguage().equals("zh") ? "changelogs.md" : "changelogs.en.md")) {
                throw new AssertionError(locale);
            }
            String text = DashboardChangelog.readReleases(Files.newInputStream(Path.of(file)));
            if (!text.startsWith("## ModernUI Lumen ") || text.contains("[CN]") ||
                    text.lines().filter(line -> line.startsWith("## ")).count() != 3) {
                throw new AssertionError(file);
            }
        }
        String released = "## ModernUI Lumen 1.0\n\n- 修复\n### Details\n\nA😀B";
        String input = "# Changelog\n## Unreleased\nDraft\n" + released + "\n## Older\nOther";
        if (!released.equals(parse(input))) throw new AssertionError("Unexpected release boundaries");
        try {
            parse("# Changelog\n## Unreleased\nDraft only");
            throw new AssertionError("Missing releases should trigger the bundled fallback");
        } catch (IOException expected) {
            // No published notes in the response.
        }
    }

    private static String parse(String input) throws IOException {
        return DashboardChangelog.readReleases(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)));
    }
}
