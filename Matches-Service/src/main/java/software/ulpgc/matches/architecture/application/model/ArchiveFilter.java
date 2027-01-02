package software.ulpgc.matches.architecture.application.model;

import java.time.LocalDate;

public record ArchiveFilter(String name, LocalDate date, int page) {
    public ArchiveFilter {
        name = name == null ? "" : name.strip();
        if (name.codePointCount(0, name.length()) > 50 || name.codePoints().anyMatch(Character::isISOControl) || page < 1) {
            throw new IllegalArgumentException("Invalid archive filters");
        }
    }
    public long offset() { return (page - 1L) * ArchivePage.SIZE; }
}
