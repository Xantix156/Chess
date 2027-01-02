package software.ulpgc.matches.architecture.application.domain;

import java.text.Normalizer;
import java.util.Locale;

public final class ArchiveNames {
    private ArchiveNames() {}
    public static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
