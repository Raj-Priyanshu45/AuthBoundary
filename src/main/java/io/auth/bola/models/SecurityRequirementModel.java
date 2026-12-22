package io.auth.bola.models;

import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.Map;

@Getter
@Setter
public class SecurityRequirementModel {
    //it is used to define what are the available way to authenticate to an api
    private Map<String, List<String>> schemes;

    //how does the complete security class should be looking like
//    components:
//    securitySchemes:
//    bearerAuth:
//    type: http
//    scheme: bearer
//    bearerFormat: JWT
//
//    apiKeyAuth:
//    type: apiKey
//    name: X-API-Key
//    in: header
//
//    security:
//            - bearerAuth: []
//
//    paths:
//            /users:
//    get:
//    summary: Get users
//
//  /login:
//    post:
//    security: []
//
//            /admin:
//    get:
//    security:
//            - bearerAuth: []
//    apiKeyAuth: []
}
