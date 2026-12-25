package io.auth.bola.mapper;

import io.auth.bola.models.ApiInventory;
import io.auth.bola.models.OAuthFlowModel;
import io.auth.bola.models.SecurityRequirementModel;
import io.auth.bola.models.SecuritySchemeModel;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.OAuthFlows;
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

        securityModel.setDescription(swaggerScheme.getDescription());
        securityModel.setOpenIdConnectUrl(swaggerScheme.getOpenIdConnectUrl());

        OAuthFlows flows = swaggerScheme.getFlows();
        if (flows != null) {
            Map<String, OAuthFlowModel> mapped = new LinkedHashMap<>();
            addFlow(mapped, "implicit", flows.getImplicit());
            addFlow(mapped, "password", flows.getPassword());
            addFlow(mapped, "clientCredentials", flows.getClientCredentials());
            addFlow(mapped, "authorizationCode", flows.getAuthorizationCode());
            securityModel.setFlows(mapped);
        }

        return securityModel;
    }

    private void addFlow(Map<String, OAuthFlowModel> target, String name, OAuthFlow flow) {
        if (flow == null) {
            return;
        }
        OAuthFlowModel model = new OAuthFlowModel();
        model.setAuthorizationUrl(flow.getAuthorizationUrl());
        model.setTokenUrl(flow.getTokenUrl());
        model.setRefreshUrl(flow.getRefreshUrl());
        if (flow.getScopes() != null) {
            model.setScopes(new LinkedHashMap<>(flow.getScopes()));
        }
        target.put(name, model);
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
