package io.auth.bola;

import io.auth.bola.mapper.ContentMapper;
import io.auth.bola.mapper.OperationMapper;
import io.auth.bola.mapper.ParameterMapper;
import io.auth.bola.mapper.ReferenceResolver;
import io.auth.bola.mapper.RequestResponseMapper;
import io.auth.bola.mapper.SchemaMapper;
import io.auth.bola.mapper.SecurityMapper;
import io.auth.bola.models.ApiInventory;
import io.auth.bola.models.ApiOperations;
import io.auth.bola.models.ApiParameter;
import io.auth.bola.models.MediaTypeModel;
import io.auth.bola.models.SchemaModel;
import io.auth.bola.models.SecuritySchemeModel;
import io.auth.bola.parser.OpenAPIDocumentReader;
import io.auth.bola.parser.SafeDocumentFetcher;
import io.auth.bola.service.PopulationService;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PopulationServiceTest {

    private final OpenAPIDocumentReader reader =
            new OpenAPIDocumentReader(new SafeDocumentFetcher(false));
    private final SchemaMapper schemaMapper = new SchemaMapper();
    private final SecurityMapper securityMapper = new SecurityMapper();
    private final ReferenceResolver referenceResolver = new ReferenceResolver();
    private final ContentMapper contentMapper =
            new ContentMapper(schemaMapper, referenceResolver);
    private final ParameterMapper parameterMapper =
            new ParameterMapper(referenceResolver, schemaMapper);
    private final RequestResponseMapper requestResponseMapper =
            new RequestResponseMapper(referenceResolver, contentMapper);
    private final OperationMapper operationMapper =
            new OperationMapper(
                    parameterMapper,
                    requestResponseMapper,
                    securityMapper,
                    referenceResolver
            );
    private final PopulationService service = new PopulationService(
            reader, operationMapper, schemaMapper, securityMapper
    );

    private ApiInventory populate(String yaml) {
        return service.populateFrom(reader.read(yaml));
    }

    @Test
    void createsOneOperationPerMethod() {
        ApiInventory inventory = populate("""
                openapi: 3.0.3
                info: {title: T, version: "1"}
                paths:
                  /users:
                    get:
                      responses: {"200": {description: ok}}
                    post:
                      responses: {"201": {description: created}}
                """);

        assertThat(inventory.getOperations())
                .extracting(ApiOperations::getMethod)
                .containsExactlyInAnyOrder("GET", "POST");
    }

    @Test
    void mergesReferencedAndOverriddenParameters() {
        ApiInventory inventory = populate("""
                openapi: 3.0.3
                info: {title: T, version: "1"}
                paths:
                  /users/{id}:
                    parameters:
                      - $ref: '#/components/parameters/UserId'
                      - {name: page, in: query, description: path, schema: {type: integer}}
                    get:
                      parameters:
                        - {name: page, in: query, description: operation, schema: {type: integer}}
                        - $ref: '#/components/parameters/Trace'
                      responses: {"200": {description: ok}}
                components:
                  parameters:
                    UserId: {name: id, in: path, required: true, schema: {type: string}}
                    Trace: {name: trace, in: header, schema: {type: string}}
                """);

        assertThat(inventory.getOperations().get(0).getParameters())
                .extracting(ApiParameter::getName)
                .containsExactly("id", "page", "trace");
        assertThat(inventory.getOperations().get(0).getParameters().get(1).getDesc())
                .isEqualTo("operation");
    }

    @Test
    void warnsOnMissingReference() {
        ApiInventory inventory = populate("""
                openapi: 3.0.3
                info: {title: T, version: "1"}
                paths:
                  /a:
                    get:
                      parameters:
                        - $ref: '#/components/parameters/Nope'
                      responses: {"200": {description: ok}}
                """);

        assertThat(inventory.getOperations()).hasSize(1);
        assertThat(inventory.getOperations().get(0).getParameters()).isEmpty();
        assertThat(inventory.getParserDiag())
                .anyMatch(message -> message.contains("parameters/Nope"));
    }

    @Test
    void warnsOnCircularReference() {
        ApiInventory inventory = populate("""
                openapi: 3.0.3
                info: {title: T, version: "1"}
                paths:
                  /a:
                    get:
                      parameters:
                        - $ref: '#/components/parameters/A'
                      responses: {"200": {description: ok}}
                components:
                  parameters:
                    A: {$ref: '#/components/parameters/B'}
                    B: {$ref: '#/components/parameters/A'}
                """);

        assertThat(inventory.getOperations()).hasSize(1);
        assertThat(inventory.getOperations().get(0).getParameters()).isEmpty();
        assertThat(inventory.getParserDiag())
                .anyMatch(message -> message.contains("Circular parameter reference"));
    }

    @Test
    void mapsNestedObjectsAndArrays() {
        SchemaModel user = populate("""
                openapi: 3.0.3
                info: {title: T, version: "1"}
                paths: {}
                components:
                  schemas:
                    User:
                      type: object
                      properties:
                        addresses:
                          type: array
                          items:
                            type: object
                            properties:
                              city: {type: string}
                """).getComponentSchema().get("User");

        assertThat(user.getProperties().get("addresses").getItems()
                .getProperties().get("city").getTypes())
                .containsExactly("string");
    }

    @Test
    void keepsAllOpenApi31Types() {
        SchemaModel value = populate("""
                openapi: 3.1.0
                info: {title: T, version: "1"}
                paths: {}
                components:
                  schemas:
                    Value:
                      type: [string, integer, "null"]
                """).getComponentSchema().get("Value");

        assertThat(value.getTypes()).containsExactlyInAnyOrder("string", "integer");
        assertThat(value.getNullable()).isTrue();
    }

    @Test
    void mapsRequestBodyAndPlainExample() {
        MediaTypeModel json = populate("""
                openapi: 3.0.3
                info: {title: T, version: "1"}
                paths:
                  /users:
                    post:
                      requestBody:
                        required: true
                        content:
                          application/json:
                            schema: {type: object}
                            example: {name: Asha}
                      responses: {"201": {description: created}}
                """).getOperations().get(0).getRequestBody().getContent().get("application/json");

        assertThat(json.getExamples().get("default")).isEqualTo(Map.of("name", "Asha"));
    }

    @Test
    void keepsGlobalAndEmptyOperationSecurityApart() {
        ApiInventory inventory = populate("""
                openapi: 3.0.3
                info: {title: T, version: "1"}
                security:
                  - bearer: []
                paths:
                  /login:
                    post:
                      security: []
                      responses: {"200": {description: ok}}
                components:
                  securitySchemes:
                    bearer: {type: http, scheme: bearer}
                """);

        assertThat(inventory.getGlobalSecurity()).hasSize(1);
        assertThat(inventory.getOperations().get(0).isSecurityDeclared()).isTrue();
        assertThat(inventory.getOperations().get(0).getSecurityRequirement()).isEmpty();
    }

    @Test
    void keepsParserMessages() {
        ApiInventory inventory = populate("""
                openapi: 3.0.3
                info: {title: T, version: "1"}
                paths:
                  /a:
                    get: {}
                """);

        assertThat(inventory.getParserDiag()).isNotEmpty();
    }

    @Test
    void readsReferencedPath() {
        ApiInventory inventory = populate("""
                openapi: 3.1.0
                info: {title: T, version: "1"}
                paths:
                  /users:
                    $ref: '#/components/pathItems/Users'
                components:
                  pathItems:
                    Users:
                      get:
                        responses: {"200": {description: ok}}
                """);

        assertThat(inventory.getOperations()).hasSize(1);
    }

    @Test
    void resolvesReferencedExample() {
        MediaTypeModel json = populate("""
                openapi: 3.0.3
                info: {title: T, version: "1"}
                paths:
                  /users:
                    get:
                      responses:
                        "200":
                          description: ok
                          content:
                            application/json:
                              examples:
                                admin: {$ref: '#/components/examples/Admin'}
                components:
                  examples:
                    Admin: {value: {name: Asha}}
                """).getOperations().get(0).getResponses().get("200")
                .getContent().get("application/json");

        assertThat(json.getExamples().get("admin")).isEqualTo(Map.of("name", "Asha"));
    }

    @Test
    void mapsOAuthFlows() {
        SecuritySchemeModel oauth = populate("""
                openapi: 3.0.3
                info: {title: T, version: "1"}
                paths: {}
                components:
                  securitySchemes:
                    oauth:
                      type: oauth2
                      flows:
                        clientCredentials:
                          tokenUrl: https://example.com/token
                          scopes: {read: Read data}
                """).getSecuritySchema().get("oauth");

        assertThat(oauth.getFlows().get("clientCredentials").getScopes())
                .containsEntry("read", "Read data");
    }
}
