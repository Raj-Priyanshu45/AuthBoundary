package io.auth.bola.models;

import lombok.Getter;
import lombok.Setter;

import java.util.Map;

@Getter
@Setter
public class SecuritySchemeModel {
    //identifies the name of the security schema
    private String name;
    //defines the type as
//    http	- HTTP authentication
//    apiKey -	API key authentication
//    oauth2 -	OAuth 2.0
//    OpenID Connect - 	OpenID Connect
    private String type;
    //it defines the inner schema of the methods as for http basic or bearer
    private String scheme;
    //define the format of the bearer token as JWT
    private String bearerFormat;
    //stores the name of parameter used as both param name and param key is used for only apikey auth
    private String parameterName;
    //stores where the token is going to send from
    //as examples
//    Value	Meaning	Example
//    header	- HTTP header	X-API-Key: abc123
//    query	URL - query parameter	?api_key=abc123
//    cookie -	Cookie	api_key=abc123
    private String parameterLoc;
    private String description;
    private String openIdConnectUrl;
    private Map<String, OAuthFlowModel> flows;

    //example of api key auth
//    apiKeyAuth:
//    type: apiKey
//    name: X-API-Key
//    in: header

    //example of JWT bearer token here param name and loc is null
//    bearerAuth:
//    type: http
//    scheme: bearer
//    bearerFormat: JWT
}
