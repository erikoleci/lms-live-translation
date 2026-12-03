package com.tili.livetranslation.rest;

import com.tili.livetranslation.domain.LiveSession;
import com.tili.livetranslation.service.QrCodeService;
import com.tili.livetranslation.service.SessionService;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.Map;
import java.util.UUID;

/** Spec 6.1 "QR Code": QR image or QR payload. {@code ?baseUrl=} lets the frontend use its own public origin. */
@Path("/api/sessions/{sessionId}/qr-code")
public class QrCodeResource {

    @Inject
    QrCodeService qrCodeService;

    @Inject
    SessionService sessionService;

    @GET
    @Produces("image/png")
    public Response getQrImage(@PathParam("sessionId") UUID sessionId, @QueryParam("baseUrl") String baseUrl,
                               @QueryParam("size") @DefaultValue("320") int size) {
        LiveSession session = sessionService.getOrThrow(sessionId);
        byte[] png = qrCodeService.generateQrPng(qrCodeService.buildJoinUrl(session.joinCode, baseUrl),
                Math.max(128, Math.min(size, 1024)));
        return Response.ok(png).header("Cache-Control", "public, max-age=300").build();
    }

    @GET
    @Path("/payload")
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, String> getQrPayload(@PathParam("sessionId") UUID sessionId,
                                            @QueryParam("baseUrl") String baseUrl) {
        LiveSession session = sessionService.getOrThrow(sessionId);
        return Map.of(
                "joinCode", session.joinCode,
                "joinUrl", qrCodeService.buildJoinUrl(session.joinCode, baseUrl)
        );
    }
}
