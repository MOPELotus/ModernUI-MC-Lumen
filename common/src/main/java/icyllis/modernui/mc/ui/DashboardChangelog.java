package icyllis.modernui.mc.ui;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

final class DashboardChangelog {

    private static final String RELEASE = "## ModernUI Lumen ";
    private static final int MAX_RELEASES = 3;

    private DashboardChangelog() {}

    static String fileName(Locale locale) {
        return "zh".equals(locale.getLanguage()) ? "changelogs.md" : "changelogs.en.md";
    }

    static String load(String file) throws IOException {
        try {
            var connection = (HttpURLConnection) URI.create(
                    "https://raw.githubusercontent.com/MOPELotus/ModernUI-MC-Lumen/refs/heads/master/" + file
            ).toURL().openConnection();
            try {
                connection.setConnectTimeout(4000);
                connection.setReadTimeout(5000);
                return readReleases(connection.getInputStream());
            } finally {
                connection.disconnect();
            }
        } catch (IOException offline) {
            InputStream local = DashboardChangelog.class.getResourceAsStream("/assets/modernui/lumen/" + file);
            if (local == null) throw offline;
            return readReleases(local);
        }
    }

    static String readReleases(InputStream stream) throws IOException {
        // The repository also contains a language switcher, draft notes and older Core history.
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            var notes = new StringBuilder();
            int releases = 0;
            for (String line; (line = reader.readLine()) != null; ) {
                if (line.startsWith(RELEASE)) {
                    if (releases == MAX_RELEASES) break;
                    releases++;
                } else if (releases == 0) {
                    continue;
                } else if (line.startsWith("## ") || line.startsWith("# ")) {
                    break;
                }
                notes.append(line).append('\n');
            }
            if (releases == 0) throw new IOException("No Lumen release notes found");
            return notes.toString().stripTrailing();
        }
    }
}
