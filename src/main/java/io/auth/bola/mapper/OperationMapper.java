package io.auth.bola.mapper;

import io.auth.bola.models.ApiInventory;
import io.auth.bola.models.ApiOperations;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.parameters.Parameter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class OperationMapper {

    private final ParameterMapper parameterMapper;
    private final RequestResponseMapper requestResponseMapper;
    private final SecurityMapper securityMapper;
    private final ReferenceResolver referenceResolver;

    public void populateOperations(OpenAPI openAPI, ApiInventory inventory) {

        List<ApiOperations> operations = new ArrayList<>();

        if (openAPI.getPaths() == null) {
            inventory.setOperations(operations);
            return;
        }

        openAPI.getPaths().forEach((path, declared) -> {
            if (declared == null) {
                return;
            }
            PathItem pathItem = referenceResolver.resolvePathItem(declared, openAPI);
            if (pathItem == null) {
                inventory.getParserDiag().add(
                        "Endpoints not read for " + path + ": " + declared.get$ref());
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
                apiOperation.setMethod(method.name());
                apiOperation.setOperationId(operation.getOperationId());
                apiOperation.setSummary(operation.getSummary());
                apiOperation.setTags(operation.getTags());

                List<Parameter> mergedParameters = parameterMapper.getMergedParameters(
                        openAPI,
                        pathItem.getParameters(),
                        operation.getParameters(),
                        inventory.getParserDiag()
                );
                apiOperation.setParameters(
                        parameterMapper.populateParameters(mergedParameters)
                );

                apiOperation.setRequestBody(
                        requestResponseMapper.populateRequestBody(
                                operation.getRequestBody(),
                                openAPI,
                                inventory.getParserDiag()
                        )
                );

                apiOperation.setResponses(
                        requestResponseMapper.populateResponses(
                                operation.getResponses(),
                                openAPI,
                                inventory.getParserDiag()
                        )
                );

                apiOperation.setSecurityDeclared(operation.getSecurity() != null);
                apiOperation.setSecurityRequirement(
                        securityMapper.populateSecurityRequirements(operation.getSecurity())
                );

                apiOperation.setDeprecated(Boolean.TRUE.equals(operation.getDeprecated()));

                operations.add(apiOperation);
            });
        });

        inventory.setOperations(operations);
    }
}
