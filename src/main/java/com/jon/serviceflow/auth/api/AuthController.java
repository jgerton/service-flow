package com.jon.serviceflow.auth.api;

import com.jon.serviceflow.auth.application.AuthService;
import com.jon.serviceflow.auth.application.ServiceFlowPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Access-token issuance and current identity")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(
            summary = "Exchange email and password for an access token",
            description = "Public endpoint. Unknown users, inactive users, and invalid passwords return the same 401 response.")
    @SecurityRequirements
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            content = @Content(examples = @ExampleObject(
                    name = "dispatcher login",
                    value = "{\"email\":\"dispatcher@serviceflow.local\",\"password\":\"serviceflow-demo\"}")))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Bearer access token",
                content = @Content(examples = @ExampleObject(
                        value = "{\"accessToken\":\"header.payload.signature\",\"tokenType\":\"Bearer\",\"expiresIn\":3600}"))),
        @ApiResponse(
                responseCode = "401",
                description = "Credentials were not accepted",
                content = @Content(examples = @ExampleObject(
                        value = "{\"status\":401,\"code\":\"AUTHENTICATION_FAILED\",\"detail\":\"The supplied credentials are invalid.\"}")))
    })
    public AccessTokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    @Operation(
            summary = "Get the authenticated user's identity",
            description = "Roles: ADMIN, DISPATCHER, or TECHNICIAN. Returns the technician link when present.")
    @SecurityRequirement(name = "bearerAuth")
    public CurrentUserResponse currentUser(
            @AuthenticationPrincipal ServiceFlowPrincipal principal) {
        return authService.currentUser(principal);
    }
}
