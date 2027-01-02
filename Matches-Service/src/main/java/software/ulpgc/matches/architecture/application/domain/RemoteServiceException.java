package software.ulpgc.matches.architecture.application.domain;

public class RemoteServiceException extends RuntimeException {
    public RemoteServiceException(Throwable cause) { super(cause); }
    public RemoteServiceException(String message) { super(message); }
}
