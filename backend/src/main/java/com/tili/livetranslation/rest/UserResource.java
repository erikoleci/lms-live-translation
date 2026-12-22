package com.tili.livetranslation.rest;

import com.tili.livetranslation.dto.AuthDtos.*;
import com.tili.livetranslation.service.AccountService;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.UUID;

/** The superadmin manages admins (and may help any teacher); an admin manages its own teachers. */
@Path("/api/users")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class UserResource {

    @Inject
    AccountService accounts;

    @GET
    public List<UserRow> list() {
        return accounts.list();
    }

    @POST
    public Response create(CreateUserRequest req) {
        return Response.status(Response.Status.CREATED).entity(accounts.create(req)).build();
    }

    @PATCH
    @Path("/{id}")
    public UserRow update(@PathParam("id") UUID id, UpdateUserRequest req) {
        return accounts.update(id, req);
    }

    @POST
    @Path("/{id}/reset-password")
    public UserWithPassword resetPassword(@PathParam("id") UUID id) {
        return accounts.resetPassword(id);
    }

    @DELETE
    @Path("/{id}")
    public Response delete(@PathParam("id") UUID id) {
        accounts.delete(id);
        return Response.noContent().build();
    }
}
