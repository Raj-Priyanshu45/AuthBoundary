package io.auth.bola.service;

import io.auth.bola.models.*;
import io.auth.bola.parser.OpenAPIDocumentReader;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;

@Service
@RequiredArgsConstructor
public class PopulationService {

    private final OpenAPIDocumentReader parser;

    public ApiInventory populateVar(OpenAPI openAPI) {

        ApiInventory inventory = new ApiInventory();

        populateInventory(openAPI, inventory);

        populateOperations(openAPI, inventory);

        populateComponentSchemas(openAPI, inventory);

        populateSecuritySchemes(openAPI, inventory);

        populateGlobalSecurity(openAPI, inventory);

        return inventory;
    }


    public void getOpenApiByUrl(String uri){
        populateVar(
                parser.getSwaggerParserResultViaUri(uri)
        );
    }

    public void getOpenApiByFile(MultipartFile file) throws IOException {
        populateVar(
                parser.getSwaggerParserResultViaFile(file)
        );
    }

    private void populateInventory(
            OpenAPI openAPI,
            ApiInventory inventory) {

        if (openAPI.getInfo() != null) {

            inventory.setTitle(
                    openAPI.getInfo().getTitle()
            );

            inventory.setApiVersion(
                    openAPI.getInfo().getVersion()
            );
        }

        inventory.setSpecificationVersion(
                openAPI.getOpenapi()
        );

        List<String> serverUrls = new ArrayList<>();

        if (openAPI.getServers() != null) {

            for (Server server : openAPI.getServers()) {
                serverUrls.add(server.getUrl());
            }

        }

        inventory.setServerUrl(serverUrls);
    }

    private void populateOperations(
            OpenAPI openAPI,
            ApiInventory inventory) {

        List<ApiOperations> operations = new ArrayList<>();

        if (openAPI.getPaths() == null) {
            inventory.setOperations(operations);
            return;
        }

        openAPI.getPaths().forEach((path, pathItem) -> pathItem.readOperationsMap()
                .forEach((method, operation) -> {

                    ApiOperations apiOperation = new ApiOperations();

                    // Basic information
                    apiOperation.setPath(path);

                    apiOperation.setMethod(
                            HttpMethod.valueOf(method.name())
                    );

                    apiOperation.setOperationId(
                            operation.getOperationId()
                    );

                    apiOperation.setSummary(
                            operation.getSummary()
                    );

                    apiOperation.setTags(
                            operation.getTags()
                    );

                    // Parameters
                    apiOperation.setParameters(
                            populateParameters(
                                    getMergedParameters(
                                            pathItem.getParameters(),
                                            operation.getParameters()
                                    )
                            )
                    );

                    // Request body
                    apiOperation.setRequestBody(
                            populateRequestBody(
                                    operation.getRequestBody()
                            )
                    );

                    // Responses
                    apiOperation.setResponses(
                            populateResponses(
                                    operation.getResponses()
                            )
                    );

                    // Security
                    apiOperation.setSecurityDeclared(
                            operation.getSecurity() != null
                    );

                    apiOperation.setSecurityRequirement(
                            populateSecurityRequirements(
                                    operation.getSecurity()
                            )
                    );

                    // Deprecated
                    apiOperation.setDeprecated(
                            Boolean.TRUE.equals(operation.getDeprecated())
                    );

                    operations.add(apiOperation);

                }));

        inventory.setOperations(operations);
    }

    private List<Parameter> getMergedParameters(
            List<Parameter> pathParameters,
            List<Parameter> operationParameters) {

        Map<String, Parameter> merged = new LinkedHashMap<>();

        if (pathParameters != null) {
            for (Parameter parameter : pathParameters) {

                String key = parameter.getName() + "|" + parameter.getIn();

                merged.put(key, parameter);
            }
        }

        if (operationParameters != null) {
            for (Parameter parameter : operationParameters) {

                String key = parameter.getName() + "|" + parameter.getIn();

                merged.put(key, parameter);
            }
        }

        return new ArrayList<>(merged.values());
    }
    private SchemaModel populateScheme(String name , Schema<?> swaggerSchema) {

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
                    new HashSet<>(swaggerSchema.getRequired())
            );
        }

        if (swaggerSchema.getEnum() != null) {
            schemaModel.setEnumValues(
                    new ArrayList<>(swaggerSchema.getEnum()) {
                    }
            );
        }

        schemaModel.setExample(swaggerSchema.getExample());
        schemaModel.setDefaultValue(swaggerSchema.getDefault());

        if (swaggerSchema.getProperties() != null) {

            Map<String , SchemaModel> properties = new HashMap<>();

            swaggerSchema.getProperties().forEach( (propName , propScheme) -> properties.put(
                    propName ,
                    populateScheme(propName , propScheme)
            ));

            schemaModel.setProperties(properties);
        }

        if (swaggerSchema.getItems() != null) {
            schemaModel.setItems(
                    populateScheme(null ,
                            swaggerSchema.getItems())
            );
        }

        populateConstraints(swaggerSchema , schemaModel);

        if (swaggerSchema.getAllOf() != null) {
            schemaModel.setAllOf(
                    populateSchemaList(swaggerSchema.getAllOf())
            );
        }

        if (swaggerSchema.getOneOf() != null) {
            schemaModel.setOneOf(
                    populateSchemaList(swaggerSchema.getOneOf())
            );
        }

        if (swaggerSchema.getAnyOf() != null) {
            schemaModel.setAnyOf(
                    populateSchemaList(swaggerSchema.getAnyOf())
            );
        }

        return schemaModel;
    }


    //all 3 allOf oneOf and anyOf contains schema so just reusable comp are referenced not whole
    private List<SchemaModel> populateSchemaList(List<Schema> swaggerSchema) {

        List<SchemaModel> schemaModels = new ArrayList<>();

        if (swaggerSchema == null) {
            return schemaModels;
        }

        for (Schema<?> schema : swaggerSchema) {

            schemaModels.add(
                    populateScheme(null ,
                            schema)
            );
        }
        return schemaModels;
    }

    private void populateConstraints(Schema<?> swaggerSchema, SchemaModel schemaModel) {

        Map<String, Object> constraints = new HashMap<>();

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

    private void populateComponentSchemas(
            OpenAPI openAPI,
            ApiInventory inventory) {

        if (openAPI.getComponents() == null ||
                openAPI.getComponents().getSchemas() == null) {
            return;
        }

        Map<String, SchemaModel> schemas = new HashMap<>();

        openAPI.getComponents().getSchemas()
                .forEach((name, schema) -> schemas.put(
                        name,
                        populateScheme(name, schema)
                ));

        inventory.setComponentSchema(schemas);
    }

    private ApiParameter populateParameter(Parameter parameter) {

        ApiParameter apiParameter = new ApiParameter();

        apiParameter.setName(parameter.getName());
        apiParameter.setLocation(parameter.getIn());

        apiParameter.setRequired(
                Boolean.TRUE.equals(parameter.getRequired())
        );

        apiParameter.setDesc(parameter.getDescription());

        apiParameter.setSchema(
                populateScheme(parameter.getName(), parameter.getSchema())
        );

        return apiParameter;
    }

    private List<ApiParameter> populateParameters(
            List<Parameter> swaggerParameters) {

        List<ApiParameter> parameters = new ArrayList<>();

        if (swaggerParameters == null) {
            return parameters;
        }

        for (Parameter parameter : swaggerParameters) {
            parameters.add(populateParameter(parameter));
        }

        return parameters;
    }


    private MediaTypeModel populateMediaType(
            String mediaTypeName,
            io.swagger.v3.oas.models.media.MediaType swaggerMediaType) {

        MediaTypeModel mediaTypeModel = new MediaTypeModel();

        mediaTypeModel.setMediaType(mediaTypeName);

        mediaTypeModel.setSchema(
                populateScheme(null, swaggerMediaType.getSchema())
        );

        Map<String, Object> examples = new HashMap<>();

        if (swaggerMediaType.getExample() != null) {
            examples.put("default", swaggerMediaType.getExample());
        }

        if (swaggerMediaType.getExamples() != null) {

            swaggerMediaType.getExamples().forEach((name, example) -> {

                if (example.getValue() != null) {
                    examples.put(name, example.getValue());
                } else if (example.getExternalValue() != null) {
                    examples.put(name, example.getExternalValue());
                }

            });
        }

        mediaTypeModel.setExamples(examples);

        return mediaTypeModel;
    }


    private Map<String, MediaTypeModel> populateContent(Content content) {

        Map<String, MediaTypeModel> mappedContent = new HashMap<>();

        if (content == null) {
            return mappedContent;
        }

        content.forEach((mediaTypeName, mediaType) -> mappedContent.put(
                mediaTypeName,
                populateMediaType(mediaTypeName, mediaType)
        ));

        return mappedContent;
    }

    private RequestBodyModel populateRequestBody(
            io.swagger.v3.oas.models.parameters.RequestBody swaggerBody) {

        if (swaggerBody == null) {
            return null;
        }

        RequestBodyModel requestBodyModel = new RequestBodyModel();

        requestBodyModel.setReq(
                Boolean.TRUE.equals(swaggerBody.getRequired())
        );

        requestBodyModel.setContent(
                populateContent(swaggerBody.getContent())
        );

        return requestBodyModel;
    }

    private ApiResponseModel populateResponse(
            String statusCode,
            io.swagger.v3.oas.models.responses.ApiResponse swaggerResponse) {

        ApiResponseModel responseModel = new ApiResponseModel();

        responseModel.setStatusCode(statusCode);

        responseModel.setDesc(swaggerResponse.getDescription());

        responseModel.setContent(
                populateContent(swaggerResponse.getContent())
        );

        return responseModel;
    }

    private Map<String, ApiResponseModel> populateResponses(
            ApiResponses swaggerResponses) {

        Map<String, ApiResponseModel> responses = new HashMap<>();

        if (swaggerResponses == null) {
            return responses;
        }

        swaggerResponses.forEach((statusCode, response) -> responses.put(
                statusCode,
                populateResponse(statusCode, response)
        ));

        return responses;
    }


    private SecuritySchemeModel populateSecurityScheme(
            String name,
            SecurityScheme swaggerScheme) {

        SecuritySchemeModel securityModel = new SecuritySchemeModel();

        securityModel.setName(name);

        if (swaggerScheme.getType() != null) {
            securityModel.setType(
                    swaggerScheme.getType().toString()
            );
        }

        securityModel.setScheme(swaggerScheme.getScheme());

        securityModel.setBearerFormat(
                swaggerScheme.getBearerFormat()
        );

        securityModel.setParameterName(swaggerScheme.getName());

        if (swaggerScheme.getIn() != null) {
            securityModel.setParameterLoc(
                    swaggerScheme.getIn().toString()
            );
        }

        return securityModel;
    }


    private SecurityRequirementModel populateSecurityRequirement(
            SecurityRequirement swaggerRequirement) {

        SecurityRequirementModel requirementModel =
                new SecurityRequirementModel();

        Map<String, List<String>> schemes = new HashMap<>();

        swaggerRequirement.forEach((name, scopes) -> schemes.put(
                name,
                scopes == null
                        ? new ArrayList<>()
                        : new ArrayList<>(scopes)
        ));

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

            requirements.add(
                    populateSecurityRequirement(requirement)
            );

        }

        return requirements;
    }

    private void populateGlobalSecurity(
            OpenAPI openAPI,
            ApiInventory inventory) {

        inventory.setGlobalSecurityDeclared(
                openAPI.getSecurity() != null
        );

        inventory.setGlobalSecurity(
                populateSecurityRequirements(openAPI.getSecurity())
        );
    }

    private void populateSecuritySchemes(
            OpenAPI openAPI,
            ApiInventory inventory) {

        if (openAPI.getComponents() == null ||
                openAPI.getComponents().getSecuritySchemes() == null) {
            return;
        }

        Map<String, SecuritySchemeModel> schemes = new HashMap<>();

        openAPI.getComponents().getSecuritySchemes()
                .forEach((name, scheme) -> schemes.put(
                        name,
                        populateSecurityScheme(name, scheme)
                ));

        inventory.setSecuritySchema(schemes);
    }
}
