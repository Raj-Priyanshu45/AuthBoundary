package io.auth.bola.mapper;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class ReferenceResolver {

    PathItem resolvePathItem(PathItem pathItem, OpenAPI openAPI) {
        Set<String> visited = new HashSet<>();
        while (pathItem != null && pathItem.get$ref() != null) {
            String ref = pathItem.get$ref();
            if (!visited.add(ref)) {
                return null;
            }
            try {
                pathItem = findPathItem(ref, openAPI);
            } catch (IllegalArgumentException ex) {
                return null;
            }
        }
        return pathItem;
    }

    private PathItem findPathItem(String ref, OpenAPI openAPI) {
        Components components = openAPI.getComponents();
        if (ref.startsWith("#/components/pathItems/")) {
            if (components == null || components.getPathItems() == null) {
                return null;
            }
            return components.getPathItems().get(extractComponentName(ref, "pathItems"));
        }
        if (ref.startsWith("#/paths/")) {
            String token = ref.substring("#/paths/".length());
            return openAPI.getPaths().get(decodeJsonPointerToken(token, ref));
        }
        return null;
    }

    Parameter resolveParameter(
            Parameter parameter,
            OpenAPI openAPI,
            List<String> diagnostics) {

        if (parameter == null) {
            diagnostics.add("Parameter entry cannot be null");
            return null;
        }

        Set<String> visited = new HashSet<>();

        while (parameter.get$ref() != null) {
            String reference = parameter.get$ref();

            if (!visited.add(reference)) {
                diagnostics.add("Circular parameter reference: " + reference);
                return null;
            }

            String name;
            try {
                name = extractComponentName(reference, "parameters");
            } catch (IllegalArgumentException ex) {
                diagnostics.add(ex.getMessage());
                return null;
            }

            if (openAPI.getComponents() == null
                    || openAPI.getComponents().getParameters() == null) {
                diagnostics.add(
                        "Document has no parameter components for reference: " + reference
                );
                return null;
            }

            parameter = openAPI.getComponents().getParameters().get(name);
            if (parameter == null) {
                diagnostics.add(
                        "Unable to resolve parameter reference: " + reference
                );
                return null;
            }
        }

        return parameter;
    }

    RequestBody resolveRequestBody(
            RequestBody body,
            OpenAPI openAPI,
            List<String> diagnostics) {

        if (body == null) {
            return null;
        }

        Set<String> visited = new HashSet<>();

        while (body.get$ref() != null) {
            String reference = body.get$ref();

            if (!visited.add(reference)) {
                diagnostics.add("Circular request body reference: " + reference);
                return null;
            }

            String name;
            try {
                name = extractComponentName(reference, "requestBodies");
            } catch (IllegalArgumentException ex) {
                diagnostics.add(ex.getMessage());
                return null;
            }

            if (openAPI.getComponents() == null
                    || openAPI.getComponents().getRequestBodies() == null) {
                diagnostics.add(
                        "Document has no request body components for reference: " + reference
                );
                return null;
            }

            body = openAPI.getComponents().getRequestBodies().get(name);
            if (body == null) {
                diagnostics.add(
                        "Unable to resolve request body reference: " + reference
                );
                return null;
            }
        }

        return body;
    }

    ApiResponse resolveResponse(
            ApiResponse response,
            OpenAPI openAPI,
            List<String> diagnostics) {

        if (response == null) {
            diagnostics.add("Response entry cannot be null");
            return null;
        }

        Set<String> visited = new HashSet<>();

        while (response.get$ref() != null) {
            String reference = response.get$ref();

            if (!visited.add(reference)) {
                diagnostics.add("Circular response reference: " + reference);
                return null;
            }

            String name;
            try {
                name = extractComponentName(reference, "responses");
            } catch (IllegalArgumentException ex) {
                diagnostics.add(ex.getMessage());
                return null;
            }

            if (openAPI.getComponents() == null
                    || openAPI.getComponents().getResponses() == null) {
                diagnostics.add(
                        "Document has no response components for reference: " + reference
                );
                return null;
            }

            response = openAPI.getComponents().getResponses().get(name);
            if (response == null) {
                diagnostics.add(
                        "Unable to resolve response reference: " + reference
                );
                return null;
            }
        }

        return response;
    }

    Example resolveExample(
            Example example,
            OpenAPI openAPI,
            List<String> diagnostics) {

        Set<String> visited = new HashSet<>();
        String prefix = "#/components/examples/";

        while (example.get$ref() != null
                && example.get$ref().startsWith(prefix)
                && visited.add(example.get$ref())) {
            Components components = openAPI.getComponents();
            if (components == null || components.getExamples() == null) {
                break;
            }
            Example target;
            try {
                target = components.getExamples()
                        .get(extractComponentName(example.get$ref(), "examples"));
            } catch (IllegalArgumentException ex) {
                diagnostics.add(ex.getMessage());
                return example;
            }
            if (target == null) {
                break;
            }
            example = target;
        }

        if (example.get$ref() != null) {
            diagnostics.add("Example reference not resolved: " + example.get$ref());
        }

        return example;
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
