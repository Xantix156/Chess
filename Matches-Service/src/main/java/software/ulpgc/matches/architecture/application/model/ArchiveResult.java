package software.ulpgc.matches.architecture.application.model;

public record ArchiveResult(ArchivePage page, String error) {
    public static ArchiveResult success(ArchivePage page) { return new ArchiveResult(page, null); }
    public static ArchiveResult invalid() { return new ArchiveResult(null, "INVALID_FILTER"); }
}
