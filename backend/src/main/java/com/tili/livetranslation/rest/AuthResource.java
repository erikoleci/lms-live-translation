package com.tili.livetranslation.rest;

import com.tili.livetranslation.dto.AuthDtos.*;
import com.tili.livetranslation.service.AccountService;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;

/** E-mail + password login for superadmin, admins and teachers. */
@Path("/api/auth")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AuthResource {

    @Inject
    AccountService accounts;

    @POST
    @Path("/login")
    public LoginResponse login(LoginRequest req) {
        return accounts.login(req);
    }

    @GET
    @Path("/me")
    public Account me() {
        return accounts.me();
    }

    @POST
    @Path("/change-password")
    public LoginResponse changePassword(ChangePasswordRequest req) {
        return accounts.changePassword(req);
    }
}
