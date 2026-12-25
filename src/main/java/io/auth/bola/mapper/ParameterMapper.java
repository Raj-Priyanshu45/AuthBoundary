package io.auth.bola.mapper;

import io.auth.bola.models.ApiParameter;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.parameters.Parameter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ParameterMapper {

    private final ReferenceResolver referenceResolver;
    private final SchemaMapper schemaMapper;

    List<Parameter> getMergedParameters(
            OpenAPI openAPI,
            List<Parameter> pathParameters,
            List<Parameter> operationParameters,
            List<String> diagnostics) {

        Map<String, Parameter> merged = new LinkedHashMap<>();

        addResolvedParameters(merged, pathParameters, openAPI, diagnostics);
        addResolvedParameters(merged, operationParameters, openAPI, diagnostics);

        return new ArrayList<>(merged.values());
    }

    private void addResolvedParameters(
            Map<String, Parameter> target,
            List<Parameter> parameters,
            OpenAPI openAPI,
            List<String> diagnostics) {

        if (parameters == null) {
            return;
        }

        for (Parameter parameter : parameters) {
            Parameter resolved = referenceResolver.resolveParameter(
                    parameter, openAPI, diagnostics
            );
            if (resolved == null) {
                continue;
            }
            String key = resolved.getName() + "|" + resolved.getIn();
            target.put(key, resolved);
        }
    }

    private ApiParameter populateParameter(Parameter parameter) {

        ApiParameter apiParameter = new ApiParameter();

        apiParameter.setName(parameter.getName());
        apiParameter.setLocation(parameter.getIn());
        apiParameter.setRequired(Boolean.TRUE.equals(parameter.getRequired()));
        apiParameter.setDesc(parameter.getDescription());
        apiParameter.setSchema(
                schemaMapper.populateSchema(parameter.getName(), parameter.getSchema())
        );

        return apiParameter;
    }

    List<ApiParameter> populateParameters(List<Parameter> swaggerParameters) {

        List<ApiParameter> parameters = new ArrayList<>();
        if (swaggerParameters == null) {
            return parameters;
        }

        for (Parameter parameter : swaggerParameters) {
            parameters.add(populateParameter(parameter));
        }

        return parameters;
    }
}
