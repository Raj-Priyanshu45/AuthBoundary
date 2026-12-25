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
import java.util.Map;

@Component
@RequiredArgsConstructor
public class RequestResponseMapper {

    private final ReferenceResolver referenceResolver;
    private final ContentMapper contentMapper;

    RequestBodyModel populateRequestBody(RequestBody swaggerBody, OpenAPI openAPI) {

        if (swaggerBody == null) {
            return null;
        }

        swaggerBody = referenceResolver.resolveRequestBody(swaggerBody, openAPI);

        RequestBodyModel requestBodyModel = new RequestBodyModel();
        requestBodyModel.setReq(Boolean.TRUE.equals(swaggerBody.getRequired()));
        requestBodyModel.setContent(
                contentMapper.populateContent(swaggerBody.getContent(), openAPI)
        );

        return requestBodyModel;
    }

    private ApiResponseModel populateResponse(
            String statusCode,
            ApiResponse swaggerResponse,
            OpenAPI openAPI) {

        swaggerResponse = referenceResolver.resolveResponse(swaggerResponse, openAPI);

        ApiResponseModel responseModel = new ApiResponseModel();
        responseModel.setStatusCode(statusCode);
        responseModel.setDesc(swaggerResponse.getDescription());
        responseModel.setContent(
                contentMapper.populateContent(swaggerResponse.getContent(), openAPI)
        );

        return responseModel;
    }

    Map<String, ApiResponseModel> populateResponses(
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
}
