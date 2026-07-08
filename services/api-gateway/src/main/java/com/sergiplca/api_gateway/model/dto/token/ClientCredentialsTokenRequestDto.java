package com.sergiplca.api_gateway.model.dto.token;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "DTO to request an access token via client_credentials grant")
public class ClientCredentialsTokenRequestDto {

    @NotBlank(message = "clientId must be present and not be blank")
    @Schema(example = "payment-ops-mcp-server", description = "Client identifier")
    private String clientId;

    @NotBlank(message = "clientSecret must be present and not be blank")
    @Schema(example = "super-secret-ops-client-credential", description = "Client secret")
    private String clientSecret;
}
