package com.tili.livetranslation.exception;

import com.tili.livetranslation.provider.NoProviderAvailableException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import org.jboss.logging.Logger;

import java.util.Map;

@Provider
public class ApiExceptionMapper implements ExceptionMapper<RuntimeException> {

    private static final Logger LOG = Logger.getLogger(ApiExceptionMapper.class);

    @Override
    public Response toResponse(RuntimeException exception) {
        int status = switch (exception) {
            case NotFoundException e -> 404;
            case InvalidStateTransitionException e -> 409;
            case SessionFullException e -> 409;
            case ConflictException e -> 409;
            case TooManyRequestsException e -> 429;
            case UnauthorizedException e -> 401;
            case ForbiddenException e -> 403;
            case io.quarkus.security.UnauthorizedException e -> 401;
            case io.quarkus.security.ForbiddenException e -> 403;
            case BadRequestException e -> 400;
            case jakarta.validation.ValidationException e -> 400;
            case IllegalArgumentException e -> 400;
            case NoProviderAvailableException e -> 503;
            case WebApplicationException e -> e.getResponse().getStatus();
            default -> 500;
        };

        if (status == 500) {
            LOG.error("Unhandled exception mapped to 500", exception);
        }

        String message = status == 500 ? "Internal server error" : exception.getMessage();
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(Map.of("error", message == null ? "" : message, "status", status))
                .build();
    }
}
