package io.auth.bola.mapper;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class ReferenceResolver {

    Parameter resolveParameter(Parameter parameter, OpenAPI openAPI) {

        if (parameter == null) {
            throw new IllegalArgumentException("Parameter entry cannot be null");
        }

        Set<String> visited = new HashSet<>();

        while (parameter.get$ref() != null) {
            String reference = parameter.get$ref();

            if (!visited.add(reference)) {
                throw new IllegalArgumentException(
                        "Circular parameter reference: " + reference
                );
            }

            String name = extractComponentName(reference, "parameters");

            if (openAPI.getComponents() == null
                    || openAPI.getComponents().getParameters() == null) {
                throw new IllegalArgumentException(
                        "Document has no parameter components for reference: " + reference
                );
            }

            parameter = openAPI.getComponents().getParameters().get(name);
            if (parameter == null) {
                throw new IllegalArgumentException(
                        "Unable to resolve parameter reference: " + reference
                );
            }
        }

        return parameter;
    }

    RequestBody resolveRequestBody(RequestBody body, OpenAPI openAPI) {

        if (body == null) {
            return null;
        }

        Set<String> visited = new HashSet<>();

        while (body.get$ref() != null) {
            String reference = body.get$ref();

            if (!visited.add(reference)) {
                throw new IllegalArgumentException(
                        "Circular request body reference: " + reference
                );
            }

            String name = extractComponentName(reference, "requestBodies");

            if (openAPI.getComponents() == null
                    || openAPI.getComponents().getRequestBodies() == null) {
                throw new IllegalArgumentException(
                        "Document has no request body components for reference: " + reference
                );
            }

            body = openAPI.getComponents().getRequestBodies().get(name);
            if (body == null) {
                throw new IllegalArgumentException(
                        "Unable to resolve request body reference: " + reference
                );
            }
        }

        return body;
    }

    ApiResponse resolveResponse(ApiResponse response, OpenAPI openAPI) {

        if (response == null) {
            throw new IllegalArgumentException("Response entry cannot be null");
        }

        Set<String> visited = new HashSet<>();

        while (response.get$ref() != null) {
            String reference = response.get$ref();

            if (!visited.add(reference)) {
                throw new IllegalArgumentException(
                        "Circular response reference: " + reference
                );
            }

            String name = extractComponentName(reference, "responses");

            if (openAPI.getComponents() == null
                    || openAPI.getComponents().getResponses() == null) {
                throw new IllegalArgumentException(
                        "Document has no response components for reference: " + reference
                );
            }

            response = openAPI.getComponents().getResponses().get(name);
            if (response == null) {
                throw new IllegalArgumentException(
                        "Unable to resolve response reference: " + reference
                );
            }
        }

        return response;
    }

    String extractComponentName(String reference, String componentType) {

        String prefix = "#/components/" + componentType + "/";
        if (reference == null || !reference.startsWith(prefix)) {
            throw new IllegalArgumentException(
                    "Only internal component references are supported here: " + reference
            );
        }

        String token = reference.substring(prefix.length());
        if (token.isEmpty() || token.contains("/")) {
            throw new IllegalArgumentException(
                    "Invalid component reference: " + reference
            );
        }

        return decodeJsonPointerToken(token, reference);
    }

    String decodeJsonPointerToken(String token, String originalReference) {

        StringBuilder decoded = new StringBuilder();

        for (int i = 0; i < token.length(); i++) {
            char current = token.charAt(i);

            if (current != '~') {
                decoded.append(current);
                continue;
            }

            if (i + 1 >= token.length()) {
                throw new IllegalArgumentException(
                        "Invalid JSON Pointer escape in reference: " + originalReference
                );
            }

            char escaped = token.charAt(++i);
            if (escaped == '0') {
                decoded.append('~');
            } else if (escaped == '1') {
                decoded.append('/');
            } else {
                throw new IllegalArgumentException(
                        "Invalid JSON Pointer escape in reference: " + originalReference
                );
            }
        }

        return decoded.toString();
    }
}
