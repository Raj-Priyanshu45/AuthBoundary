package io.auth.bola.models;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Getter
@Setter
public class ApiInventory {
    //state the name of the api
    private String title;
    //defines the version of OpenAPI for compatibility
    private String specificationVersion;
    //defines the target api release
    private String apiVersion;
    //store all the target based url
    private List<String> serverUrl;
    //stores all the operations discovered
    private List<ApiOperations> operations;
    //stores reusable dto schema
    private Map<String , SchemaModel> componentSchema;
    //store auth mechanism as jwt api key oauth2
    private Map<String , SecuritySchemeModel> securitySchema;
    //describes global security was defined explicitly
    private boolean globalSecurityDeclared;
    //defines auth key is req by default as bearer token
    private List<SecurityRequirementModel> globalSecurity;
    //problem found during reading the file as invalid schema or broken one
    private List<String> parserDiag = new ArrayList<>();
}
