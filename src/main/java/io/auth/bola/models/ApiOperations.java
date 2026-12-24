package io.auth.bola.models;

import lombok.Getter;
import lombok.Setter;
import org.springframework.http.HttpMethod;

import java.util.List;
import java.util.Map;

@Getter
@Setter
public class ApiOperations {
    //for defining an operation with unique specifier
    private String operationId;
    //Stores the path of the request
    private String path;
    //Method: Get , Post , Put
    private HttpMethod method;
    //provides the result
    private String summary;
    //for grouping similar operations
    private List<String> tags;
    //for storing path , cookie and those things needed
    private List<ApiParameter> parameters;
    //stores the incoming request body
    private RequestBodyModel requestBody;
    //stores the response
    private Map<String , ApiResponseModel> responses;
    //defines if a method defines extra security overriding global
    private boolean securityDeclared;
    //defines the security requirement
    private List<SecurityRequirementModel> securityRequirement;
    //defines the deprecated operations
    private boolean deprecated;
}
