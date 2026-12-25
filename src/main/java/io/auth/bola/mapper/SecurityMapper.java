package io.auth.bola.mapper;

import io.auth.bola.models.ApiInventory;
import io.auth.bola.models.SecurityRequirementModel;
import io.auth.bola.models.SecuritySchemeModel;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class SecurityMapper {

    public void populateSecuritySchemes(OpenAPI openAPI, ApiInventory inventory) {

        Map<String, SecuritySchemeModel> schemes = new LinkedHashMap<>();

        if (openAPI.getComponents() != null
                && openAPI.getComponents().getSecuritySchemes() != null) {

            openAPI.getComponents().getSecuritySchemes().forEach((name, scheme) -> {
                if (scheme != null) {
                    schemes.put(name, populateSecurityScheme(name, scheme));
                }
            });
        }

        inventory.setSecuritySchema(schemes);
    }

    private SecuritySchemeModel populateSecurityScheme(
            String name,
            SecurityScheme swaggerScheme) {

        SecuritySchemeModel securityModel = new SecuritySchemeModel();
        securityModel.setName(name);

        if (swaggerScheme.getType() != null) {
            securityModel.setType(swaggerScheme.getType().toString());
        }

        securityModel.setScheme(swaggerScheme.getScheme());
        securityModel.setBearerFormat(swaggerScheme.getBearerFormat());
        securityModel.setParameterName(swaggerScheme.getName());

        if (swaggerScheme.getIn() != null) {
            securityModel.setParameterLoc(swaggerScheme.getIn().toString());
        }

        return securityModel;
    }

    private SecurityRequirementModel populateSecurityRequirement(
            SecurityRequirement swaggerRequirement) {

        SecurityRequirementModel requirementModel = new SecurityRequirementModel();
        Map<String, List<String>> schemes = new LinkedHashMap<>();

        swaggerRequirement.forEach((name, scopes) ->
                schemes.put(
                        name,
                        scopes == null ? new ArrayList<>() : new ArrayList<>(scopes)
                )
        );

        requirementModel.setSchemes(schemes);
        return requirementModel;
    }

    List<SecurityRequirementModel> populateSecurityRequirements(
            List<SecurityRequirement> swaggerRequirements) {

        List<SecurityRequirementModel> requirements = new ArrayList<>();
        if (swaggerRequirements == null) {
            return requirements;
        }

        for (SecurityRequirement requirement : swaggerRequirements) {
            if (requirement != null) {
                requirements.add(populateSecurityRequirement(requirement));
            }
        }

        return requirements;
    }

    public void populateGlobalSecurity(OpenAPI openAPI, ApiInventory inventory) {

        inventory.setGlobalSecurityDeclared(openAPI.getSecurity() != null);
        inventory.setGlobalSecurity(
                populateSecurityRequirements(openAPI.getSecurity())
        );
    }
}
