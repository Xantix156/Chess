package software.ulpgc.matches.infrastructure.adapters;

public final class ServiceUnavailableException extends RuntimeException {
    public ServiceUnavailableException(Throwable cause) { super(cause); }
    public ServiceUnavailableException() { super("A required service returned an unexpected response"); }
}
