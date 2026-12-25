package io.auth.bola.mapper;

import io.auth.bola.models.ApiResponseModel;
import io.auth.bola.models.RequestBodyModel;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class RequestResponseMapper {

    private final ReferenceResolver referenceResolver;
    private final ContentMapper contentMapper;

    RequestBodyModel populateRequestBody(
            RequestBody swaggerBody,
            OpenAPI openAPI,
            List<String> diagnostics) {

        if (swaggerBody == null) {
            return null;
        }

        swaggerBody = referenceResolver.resolveRequestBody(
                swaggerBody, openAPI, diagnostics
        );
        if (swaggerBody == null) {
            return null;
        }

        RequestBodyModel requestBodyModel = new RequestBodyModel();
        requestBodyModel.setReq(Boolean.TRUE.equals(swaggerBody.getRequired()));
        requestBodyModel.setContent(
                contentMapper.populateContent(
                        swaggerBody.getContent(), openAPI, diagnostics
                )
        );

        return requestBodyModel;
    }

    private ApiResponseModel populateResponse(
            String statusCode,
            ApiResponse swaggerResponse,
            OpenAPI openAPI,
            List<String> diagnostics) {

        swaggerResponse = referenceResolver.resolveResponse(
                swaggerResponse, openAPI, diagnostics
        );
        if (swaggerResponse == null) {
            return null;
        }

        ApiResponseModel responseModel = new ApiResponseModel();
        responseModel.setStatusCode(statusCode);
        responseModel.setDesc(swaggerResponse.getDescription());
        responseModel.setContent(
                contentMapper.populateContent(
                        swaggerResponse.getContent(), openAPI, diagnostics
                )
        );

        return responseModel;
    }

    Map<String, ApiResponseModel> populateResponses(
            ApiResponses swaggerResponses,
            OpenAPI openAPI,
            List<String> diagnostics) {

        Map<String, ApiResponseModel> responses = new LinkedHashMap<>();
        if (swaggerResponses == null) {
            return responses;
        }

        swaggerResponses.forEach((statusCode, response) -> {
            ApiResponseModel model = populateResponse(
                    statusCode, response, openAPI, diagnostics
            );
            if (model != null) {
                responses.put(statusCode, model);
            }
        });

        return responses;
    }
}
