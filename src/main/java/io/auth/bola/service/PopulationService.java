package io.auth.bola.service;

import io.auth.bola.models.ApiInventory;
import io.auth.bola.models.ApiOperations;
import io.auth.bola.models.ApiParameter;
import io.auth.bola.models.SchemaModel;
import io.auth.bola.parser.OpenAPIDocumentReader;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.servers.Server;
import lombok.RequiredArgsConstructor;
import org.checkerframework.checker.units.qual.A;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PopulationService {

    private final OpenAPIDocumentReader parser;

    private void populateVar(OpenAPI openAPI){

        ApiInventory inventory = new ApiInventory();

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

    private void populateInventory(OpenAPI openAPI , ApiInventory inventory) {

        inventory.setTitle(openAPI.getInfo().getTitle());
        inventory.setApiVersion(openAPI.getInfo().getVersion());
        inventory.setSpecificationVersion(openAPI.getOpenapi());

        List<String> url = openAPI.getServers()
                .stream()
                .map(Server::getUrl)
                .toList();

        inventory.setServerUrl(url);

    }

    private void populateOperation(OpenAPI openAPI , ApiInventory inventory) {

        List<ApiOperations> operations = new ArrayList<>();

        openAPI.getPaths().forEach( (path , pathItem) -> {

            pathItem.readOperationsMap().forEach( (method , operation) -> {

                ApiOperations apiOperations = new ApiOperations();

                apiOperations.setPath(path);

                apiOperations.setMethod(
                        HttpMethod.valueOf(method.name())
                );

                apiOperations.setOperationId(
                        operation.getOperationId()
                );

                apiOperations.setSummary(
                        operation.getSummary()
                );

                apiOperations.setTags(
                        operation.getTags()
                );

                apiOperations.setParameters(
                        populateParameter(operation.getParameters())
                );

                operations.add(apiOperations);
            });
        });

        inventory.setOperations(operations);
    }

    private List<ApiParameter> populateParameter(
            List<Parameter> swaggerParameter
    ) {

        List<ApiParameter> parameters = new ArrayList<>();

        if (swaggerParameter == null) {
            return parameters;
        }

        for (Parameter parameter : swaggerParameter) {

            ApiParameter apiParameter = new ApiParameter();

            apiParameter.setDesc(parameter.getDescription());
            apiParameter.setLocation(parameter.getIn());
            apiParameter.setName(parameter.getName());
            apiParameter.setRequired(
                    Boolean.TRUE.equals(parameter.getRequired())
            );
            apiParameter.setSchema(
                    populateScheme(parameter.getSchema())
            );

            parameters.add(apiParameter);
        }

        return parameters;
    }

    private SchemaModel populateScheme(Schema<?> swaggerSchema) {

        if (swaggerSchema == null) {
            return null;
        }

        SchemaModel schemaModel = new SchemaModel();

        schemaModel.setType(swaggerSchema.getType());
        schemaModel.setFormat(swaggerSchema.getFormat());
        schemaModel.setDescription(swaggerSchema.getDescription());
        schemaModel.setNullable(swaggerSchema.getNullable());
        schemaModel.setReadOnly(swaggerSchema.getReadOnly());
        schemaModel.setWriteOnly(swaggerSchema.getWriteOnly());

        return schemaModel;
    }
}
