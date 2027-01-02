package software.ulpgc.matches.infrastructure.adapters;

import software.ulpgc.matches.architecture.application.domain.RemoteServiceException;

public final class ServiceUnavailableException extends RemoteServiceException {
    public ServiceUnavailableException(Throwable cause) { super(cause); }
    public ServiceUnavailableException() { super("A required service returned an unexpected response"); }
}
