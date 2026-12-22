package com.tili.livetranslation.rest;

import com.tili.livetranslation.dto.ProviderConfigRequest;
import com.tili.livetranslation.dto.ProviderConfigResponse;
import com.tili.livetranslation.security.CurrentUser;
import com.tili.livetranslation.service.ProviderConfigService;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.UUID;

/** Superadmin-only provider configuration (spec 6.1 "Provider Configuration", spec 12). */
@Path("/api/ai-providers")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AiProviderResource {

    @Inject
    ProviderConfigService providerConfigService;

    @Inject
    CurrentUser user;

    @POST
    public Response create(@Valid ProviderConfigRequest req) {
        user.requireSuperAdmin();
        var created = providerConfigService.create(req);
        return Response.status(Response.Status.CREATED).entity(providerConfigService.toResponse(created)).build();
    }

    @GET
    public List<ProviderConfigResponse> list() {
        user.requireSuperAdmin();
        return providerConfigService.listAll().stream().map(providerConfigService::toResponse).toList();
    }

    @GET
    @Path("/{providerId}")
    public ProviderConfigResponse get(@PathParam("providerId") UUID providerId) {
        user.requireSuperAdmin();
        return providerConfigService.toResponse(providerConfigService.getOrThrow(providerId));
    }

    @PATCH
    @Path("/{providerId}")
    public ProviderConfigResponse update(@PathParam("providerId") UUID providerId, ProviderConfigRequest req) {
        user.requireSuperAdmin();
        return providerConfigService.toResponse(providerConfigService.update(providerId, req));
    }

    /** Disables the provider; {@code ?hard=true} removes the configuration row. */
    @DELETE
    @Path("/{providerId}")
    public Response disable(@PathParam("providerId") UUID providerId, @QueryParam("hard") boolean hard) {
        user.requireSuperAdmin();
        providerConfigService.disable(providerId, hard);
        return Response.noContent().build();
    }
}
