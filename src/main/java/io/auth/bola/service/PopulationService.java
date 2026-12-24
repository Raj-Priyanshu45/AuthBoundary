package io.auth.bola.service;

import io.auth.bola.models.*;
import io.auth.bola.parser.OpenAPIDocumentReader;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.MediaType;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PopulationService {

    private final OpenAPIDocumentReader parser;

    /**
     * Converts the parsed Swagger OpenAPI object into AuthBoundary's root model.
     * This method does not fetch or parse the document; the Reader does that.
     */
    public ApiInventory populateVar(OpenAPI openAPI) {

        if (openAPI == null) {
            throw new IllegalArgumentException("OpenAPI document cannot be null");
        }

        ApiInventory inventory = new ApiInventory();

        populateInventory(openAPI, inventory);
        populateOperations(openAPI, inventory);
        populateComponentSchemas(openAPI, inventory);
        populateSecuritySchemes(openAPI, inventory);
        populateGlobalSecurity(openAPI, inventory);

        return inventory;
    }

    public ApiInventory getOpenApiByUrl(String uri) {
        return populateVar(parser.getSwaggerParserResultViaUri(uri));
    }

    public ApiInventory getOpenApiByFile(MultipartFile file) throws IOException {
        return populateVar(parser.getSwaggerParserResultViaFile(file));
    }

    // -------------------------------------------------------------------------
    // ApiInventory: basic API information and root-level servers
    // -------------------------------------------------------------------------

    private void populateInventory(OpenAPI openAPI, ApiInventory inventory) {

        if (openAPI.getInfo() != null) {
            inventory.setTitle(openAPI.getInfo().getTitle());
            inventory.setApiVersion(openAPI.getInfo().getVersion());
        }

        inventory.setSpecificationVersion(openAPI.getOpenapi());

        List<String> serverUrls = new ArrayList<>();
        if (openAPI.getServers() != null) {
            for (Server server : openAPI.getServers()) {
                if (server != null && server.getUrl() != null) {
                    serverUrls.add(server.getUrl());
                }
            }
        }

        inventory.setServerUrl(serverUrls);
    }

    // -------------------------------------------------------------------------
    // Operations: one ApiOperations model for every path + HTTP method
    // -------------------------------------------------------------------------

    private void populateOperations(OpenAPI openAPI, ApiInventory inventory) {

        List<ApiOperations> operations = new ArrayList<>();

        if (openAPI.getPaths() == null) {
            inventory.setOperations(operations);
            return;
        }

        openAPI.getPaths().forEach((path, pathItem) -> {
            if (pathItem == null) {
                return;
            }

            Map<PathItem.HttpMethod, Operation> pathOperations =
                    pathItem.readOperationsMap();

            if (pathOperations == null) {
                return;
            }

            pathOperations.forEach((method, operation) -> {
                if (method == null || operation == null) {
                    return;
                }

                ApiOperations apiOperation = new ApiOperations();

                apiOperation.setPath(path);
                apiOperation.setMethod(toSpringHttpMethod(method));
                apiOperation.setOperationId(operation.getOperationId());
                apiOperation.setSummary(operation.getSummary());
                apiOperation.setTags(operation.getTags());

                List<Parameter> mergedParameters = getMergedParameters(
                        openAPI,
                        pathItem.getParameters(),
                        operation.getParameters()
                );
                apiOperation.setParameters(populateParameters(mergedParameters));

                apiOperation.setRequestBody(
                        populateRequestBody(operation.getRequestBody(), openAPI)
                );

                apiOperation.setResponses(
                        populateResponses(operation.getResponses(), openAPI)
                );

                // null means inherit root security; an empty list means explicitly no security.
                apiOperation.setSecurityDeclared(operation.getSecurity() != null);
                apiOperation.setSecurityRequirement(
                        populateSecurityRequirements(operation.getSecurity())
                );

                apiOperation.setDeprecated(Boolean.TRUE.equals(operation.getDeprecated()));

                operations.add(apiOperation);
            });
        });

        inventory.setOperations(operations);
    }

    private HttpMethod toSpringHttpMethod(PathItem.HttpMethod method) {
        try {
            return HttpMethod.valueOf(method.name());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(
                    "HTTP method is not supported by Spring HttpMethod: " + method,
                    ex
            );
        }
    }

    // -------------------------------------------------------------------------
    // Parameters: resolve references before identifying/merging parameters
    // -------------------------------------------------------------------------

    private List<Parameter> getMergedParameters(
            OpenAPI openAPI,
            List<Parameter> pathParameters,
            List<Parameter> operationParameters) {

        Map<String, Parameter> merged = new LinkedHashMap<>();

        addResolvedParameters(merged, pathParameters, openAPI);
        // Operation-level values are inserted second, replacing a matching path-level value.
        addResolvedParameters(merged, operationParameters, openAPI);

        return new ArrayList<>(merged.values());
    }

    private void addResolvedParameters(
            Map<String, Parameter> target,
            List<Parameter> parameters,
            OpenAPI openAPI) {

        if (parameters == null) {
            return;
        }

        for (Parameter parameter : parameters) {
            Parameter resolved = resolveParameter(parameter, openAPI);
            String key = resolved.getName() + "|" + resolved.getIn();
            target.put(key, resolved);
        }
    }

    private Parameter resolveParameter(Parameter parameter, OpenAPI openAPI) {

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

    private ApiParameter populateParameter(Parameter parameter) {

        ApiParameter apiParameter = new ApiParameter();

        apiParameter.setName(parameter.getName());
        apiParameter.setLocation(parameter.getIn());
        apiParameter.setRequired(Boolean.TRUE.equals(parameter.getRequired()));
        apiParameter.setDesc(parameter.getDescription());
        apiParameter.setSchema(populateSchema(parameter.getName(), parameter.getSchema()));

        // The current ApiParameter model does not hold parameter content, style, explode or $ref.
        return apiParameter;
    }

    private List<ApiParameter> populateParameters(List<Parameter> swaggerParameters) {

        List<ApiParameter> parameters = new ArrayList<>();
        if (swaggerParameters == null) {
            return parameters;
        }

        for (Parameter parameter : swaggerParameters) {
            parameters.add(populateParameter(parameter));
        }

        return parameters;
    }

    // -------------------------------------------------------------------------
    // SchemaModel: recursively copy every field currently defined in SchemaModel
    // -------------------------------------------------------------------------

    private SchemaModel populateSchema(String name, Schema<?> swaggerSchema) {

        if (swaggerSchema == null) {
            return null;
        }

        SchemaModel schemaModel = new SchemaModel();

        schemaModel.setName(name);
        schemaModel.setReference(swaggerSchema.get$ref());
        schemaModel.setType(swaggerSchema.getType());
        schemaModel.setFormat(swaggerSchema.getFormat());
        schemaModel.setDescription(swaggerSchema.getDescription());
        schemaModel.setNullable(swaggerSchema.getNullable());
        schemaModel.setReadOnly(swaggerSchema.getReadOnly());
        schemaModel.setWriteOnly(swaggerSchema.getWriteOnly());

        if (swaggerSchema.getRequired() != null) {
            schemaModel.setRequiredProperties(
                    new LinkedHashSet<>(swaggerSchema.getRequired())
            );
        }

        if (swaggerSchema.getEnum() != null) {
            schemaModel.setEnumValues(new ArrayList<>(swaggerSchema.getEnum()));
        }

        schemaModel.setExample(swaggerSchema.getExample());
        schemaModel.setDefaultValue(swaggerSchema.getDefault());

        if (swaggerSchema.getProperties() != null) {
            Map<String, SchemaModel> properties = new LinkedHashMap<>();
            swaggerSchema.getProperties().forEach((propertyName, propertySchema) ->
                    properties.put(
                            propertyName,
                            populateSchema(propertyName, propertySchema)
                    )
            );
            schemaModel.setProperties(properties);
        }

        if (swaggerSchema.getItems() != null) {
            schemaModel.setItems(populateSchema(null, swaggerSchema.getItems()));
        }

        populateConstraints(swaggerSchema, schemaModel);

        if (swaggerSchema.getAllOf() != null) {
            schemaModel.setAllOf(populateSchemaList(swaggerSchema.getAllOf()));
        }

        if (swaggerSchema.getOneOf() != null) {
            schemaModel.setOneOf(populateSchemaList(swaggerSchema.getOneOf()));
        }

        if (swaggerSchema.getAnyOf() != null) {
            schemaModel.setAnyOf(populateSchemaList(swaggerSchema.getAnyOf()));
        }

        // Schema $ref values are deliberately preserved, not recursively expanded.
        // The current SchemaModel.reference field stores that relationship.
        return schemaModel;
    }

    private List<SchemaModel> populateSchemaList(List<Schema> swaggerSchemas) {

        List<SchemaModel> schemaModels = new ArrayList<>();
        if (swaggerSchemas == null) {
            return schemaModels;
        }

        for (Schema<?> schema : swaggerSchemas) {
            schemaModels.add(populateSchema(null, schema));
        }

        return schemaModels;
    }

    private void populateConstraints(Schema<?> swaggerSchema, SchemaModel schemaModel) {

        Map<String, Object> constraints = new LinkedHashMap<>();

        if (swaggerSchema.getMinimum() != null) {
            constraints.put("minimum", swaggerSchema.getMinimum());
        }
        if (swaggerSchema.getMaximum() != null) {
            constraints.put("maximum", swaggerSchema.getMaximum());
        }
        if (swaggerSchema.getMultipleOf() != null) {
            constraints.put("multipleOf", swaggerSchema.getMultipleOf());
        }
        if (swaggerSchema.getMinLength() != null) {
            constraints.put("minLength", swaggerSchema.getMinLength());
        }
        if (swaggerSchema.getMaxLength() != null) {
            constraints.put("maxLength", swaggerSchema.getMaxLength());
        }
        if (swaggerSchema.getPattern() != null) {
            constraints.put("pattern", swaggerSchema.getPattern());
        }
        if (swaggerSchema.getMinItems() != null) {
            constraints.put("minItems", swaggerSchema.getMinItems());
        }
        if (swaggerSchema.getMaxItems() != null) {
            constraints.put("maxItems", swaggerSchema.getMaxItems());
        }
        if (swaggerSchema.getUniqueItems() != null) {
            constraints.put("uniqueItems", swaggerSchema.getUniqueItems());
        }
        if (swaggerSchema.getMinProperties() != null) {
            constraints.put("minProperties", swaggerSchema.getMinProperties());
        }
        if (swaggerSchema.getMaxProperties() != null) {
            constraints.put("maxProperties", swaggerSchema.getMaxProperties());
        }

        schemaModel.setConstraints(constraints);
    }

    private void populateComponentSchemas(OpenAPI openAPI, ApiInventory inventory) {

        Map<String, SchemaModel> schemas = new LinkedHashMap<>();

        if (openAPI.getComponents() != null
                && openAPI.getComponents().getSchemas() != null) {

            openAPI.getComponents().getSchemas().forEach((name, schema) ->
                    schemas.put(name, populateSchema(name, schema))
            );
        }

        inventory.setComponentSchema(schemas);
    }

    // -------------------------------------------------------------------------
    // Request bodies, content and media types
    // -------------------------------------------------------------------------

    private RequestBody resolveRequestBody(RequestBody body, OpenAPI openAPI) {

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

    private RequestBodyModel populateRequestBody(RequestBody swaggerBody, OpenAPI openAPI) {

        if (swaggerBody == null) {
            return null;
        }

        swaggerBody = resolveRequestBody(swaggerBody, openAPI);

        RequestBodyModel requestBodyModel = new RequestBodyModel();
        requestBodyModel.setReq(Boolean.TRUE.equals(swaggerBody.getRequired()));
        requestBodyModel.setContent(populateContent(swaggerBody.getContent()));

        // Current RequestBodyModel does not store description or the original $ref.
        return requestBodyModel;
    }

    private Map<String, MediaTypeModel> populateContent(Content content) {

        Map<String, MediaTypeModel> mappedContent = new LinkedHashMap<>();
        if (content == null) {
            return mappedContent;
        }

        content.forEach((mediaTypeName, mediaType) -> {
            if (mediaType != null) {
                mappedContent.put(
                        mediaTypeName,
                        populateMediaType(mediaTypeName, mediaType)
                );
            }
        });

        return mappedContent;
    }

    private MediaTypeModel populateMediaType(String mediaTypeName, MediaType swaggerMediaType) {

        MediaTypeModel mediaTypeModel = new MediaTypeModel();
        mediaTypeModel.setMediaType(mediaTypeName);
        mediaTypeModel.setSchema(populateSchema(null, swaggerMediaType.getSchema()));

        Map<String, Object> examples = new LinkedHashMap<>();

        if (swaggerMediaType.getExample() != null) {
            examples.put("default", swaggerMediaType.getExample());
        }

        if (swaggerMediaType.getExamples() != null) {
            swaggerMediaType.getExamples().forEach((name, example) -> {
                if (example == null) {
                    return;
                }

                if (example.getValue() != null) {
                    examples.put(name, example.getValue());
                } else if (example.getExternalValue() != null) {
                    examples.put(name, example.getExternalValue());
                }
            });
        }

        mediaTypeModel.setExamples(examples);
        // Current MediaTypeModel does not store encoding or complete Example metadata.
        return mediaTypeModel;
    }

    // -------------------------------------------------------------------------
    // Responses
    // -------------------------------------------------------------------------

    private ApiResponse resolveResponse(ApiResponse response, OpenAPI openAPI) {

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

    private ApiResponseModel populateResponse(
            String statusCode,
            ApiResponse swaggerResponse,
            OpenAPI openAPI) {

        swaggerResponse = resolveResponse(swaggerResponse, openAPI);

        ApiResponseModel responseModel = new ApiResponseModel();
        responseModel.setStatusCode(statusCode);
        responseModel.setDesc(swaggerResponse.getDescription());
        responseModel.setContent(populateContent(swaggerResponse.getContent()));

        // Current ApiResponseModel does not store headers, links or original $ref.
        return responseModel;
    }

    private Map<String, ApiResponseModel> populateResponses(
            ApiResponses swaggerResponses,
            OpenAPI openAPI) {

        Map<String, ApiResponseModel> responses = new LinkedHashMap<>();
        if (swaggerResponses == null) {
            return responses;
        }

        swaggerResponses.forEach((statusCode, response) ->
                responses.put(statusCode, populateResponse(statusCode, response, openAPI))
        );

        return responses;
    }

    // -------------------------------------------------------------------------
    // Security schemes and requirements
    // -------------------------------------------------------------------------

    private void populateSecuritySchemes(OpenAPI openAPI, ApiInventory inventory) {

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

        // Current SecuritySchemeModel does not store OAuth flows or OpenID Connect URL.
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

    private List<SecurityRequirementModel> populateSecurityRequirements(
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

    private void populateGlobalSecurity(OpenAPI openAPI, ApiInventory inventory) {

        inventory.setGlobalSecurityDeclared(openAPI.getSecurity() != null);
        inventory.setGlobalSecurity(
                populateSecurityRequirements(openAPI.getSecurity())
        );
    }

    // -------------------------------------------------------------------------
    // Internal component-reference utilities
    // -------------------------------------------------------------------------

    /**
     * Supports local references of the form #/components/{componentType}/{name}.
     * The component name is one JSON Pointer token; ~1 and ~0 are decoded.
     * External URLs and references outside components are intentionally rejected.
     */
    private String extractComponentName(String reference, String componentType) {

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

    private String decodeJsonPointerToken(String token, String originalReference) {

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