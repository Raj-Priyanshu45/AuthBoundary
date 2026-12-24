# AuthBoundary – PopulationService: What changed after basic population, why, and what to study

This note explains the corrected `PopulationService.java` beside it. It is written against the current AuthBoundary domain-model structure and the source code shared from the `bola` branch. It does not claim that every OpenAPI feature is supported.

## 1. What “basic population” did

The first population methods copied simple values from the Swagger model into AuthBoundary's model:

```java
inventory.setTitle(openAPI.getInfo().getTitle());
inventory.setApiVersion(openAPI.getInfo().getVersion());
inventory.setSpecificationVersion(openAPI.getOpenapi());
```

This works because each source getter directly returns the value needed by the destination field.

The difficulty began when the source property stopped being a simple value. OpenAPI contains nested objects, maps, lists, reusable components, references and recursive schemas. These cannot be copied with one getter. They require traversal, conversion and sometimes reference resolution.

Example:

```text
OpenAPI
  -> Paths
      -> PathItem
          -> Operation
              -> RequestBody
                  -> Content
                      -> MediaType
                          -> Schema
                              -> properties
                                  -> more Schema objects
```

Each arrow means “get another object and inspect its fields”. Each conversion method turns one Swagger object into the corresponding AuthBoundary model.

## 2. Why each additional method exists

### `populateVar(OpenAPI)`

Creates one root `ApiInventory`, calls the population methods, and returns it. It is the coordinator; it should not contain every field-extraction loop.

A null check is done at the start so an invalid call fails with a clear error rather than a later `NullPointerException`.

### `populateInventory(OpenAPI, ApiInventory)`

Copies root metadata (`Info`) and root server URLs. `Info` and `Server` are Swagger library objects; AuthBoundary only stores the title, API version and URL strings.

This method currently captures root-level servers only. It does not calculate path-level or operation-level server overrides.

### `populateOperations(OpenAPI, ApiInventory)`

`openAPI.getPaths()` is a map-like structure. A path such as `/users/{id}` maps to a `PathItem`. A `PathItem` can contain multiple HTTP methods, and every method maps to an `Operation`.

Therefore two iterations are needed:

1. Iterate through each `(path, PathItem)` entry.
2. Iterate through each `(HTTP method, Operation)` entry returned by `readOperationsMap()`.

A new `ApiOperations` is created for each path/method combination. One path with GET and POST produces two `ApiOperations` objects.

`toSpringHttpMethod()` converts Swagger's method enum into the Spring `HttpMethod` used by the current `ApiOperations` model. If the method is not represented by Spring's enum, it fails explicitly instead of silently storing the wrong method.

### `getMergedParameters(...)`

OpenAPI parameters may be declared at the PathItem level or at the Operation level.

- PathItem-level parameters apply to the operations on that path.
- Operation-level parameters apply to that operation.
- An operation-level parameter with the same `(name, in)` replaces the matching path-level parameter.

The method uses a `LinkedHashMap` keyed by `name + "|" + in` to merge them. The path-level parameters are inserted first; operation-level parameters are inserted second, so the latter replace matching entries.

This method must resolve references before building the key. Otherwise two referenced parameters with `name == null` and `in == null` could both become the key `null|null`, causing one to overwrite the other.

### `addResolvedParameters(...)`

This is a small helper to avoid writing the same “resolve then insert” loop twice for path-level and operation-level parameter lists.

### `resolveParameter(...)`

An inline parameter has its `name`, `in`, `required` and `schema` fields directly available. A Reference Object may instead contain only `$ref`, for example:

```yaml
$ref: '#/components/parameters/UserId'
```

`resolveParameter()` extracts the component name (`UserId`) and looks it up in `openAPI.getComponents().getParameters()`.

It uses a `while` loop because one component can itself reference another component. A `visited` set prevents an infinite loop if references form a cycle.

The `openAPI.getComponents()` and parameter-map checks are necessary because a document may not define `components` or `components.parameters` at all.

### `extractComponentName(...)` and `decodeJsonPointerToken(...)`

A reference string is not the same thing as a map key. The helper verifies that the reference is an internal component reference of the expected type, extracts its final JSON Pointer token, and decodes JSON Pointer escapes:

- `~1` means `/`.
- `~0` means `~`.

It rejects external references and references to other document locations. That is intentional for this first implementation; it does not fetch external files.

### `populateParameter(...)` and `populateParameters(...)`

`populateParameter()` converts one Swagger `Parameter` into one `ApiParameter`.

`populateParameters()` converts the list. Keeping the one-item conversion separate makes it reusable and easier to test.

The current `ApiParameter` model only has name, location, required, description and schema. Parameter `content`, `$ref`, `style` and `explode` are not retained in this model yet.

### `populateSchema(...)`

This is the most important recursive method. A Swagger `Schema` can contain other Schema objects:

- `properties` is a map of property name to Schema.
- `items` is the Schema for each array element.
- `allOf`, `oneOf` and `anyOf` are lists of Schema objects.

The method calls itself for nested properties, array items and composition lists. This is why it can process an unknown number of properties and arbitrary nesting depth.

It also maps every field currently declared in the shared `SchemaModel`: name, reference, type, format, description, nullable, readOnly, writeOnly, properties, items, requiredProperties, enumValues, example, defaultValue, constraints, allOf, oneOf and anyOf.

The name is passed as an argument because it comes from the containing map key (for example, `User` or `username`), not necessarily from the Swagger Schema object itself.

The method preserves `$ref` in `SchemaModel.reference` instead of recursively expanding the referenced schema. That avoids blindly expanding circular schema relationships such as User -> Address -> User.

### `populateSchemaList(...)`

`allOf`, `oneOf` and `anyOf` all contain lists of Schema objects. This helper converts any of those lists using the same `populateSchema()` method rather than duplicating three loops.

### `populateConstraints(...)`

The Schema model exposes validation constraints through separate getters: minimum, maximum, multipleOf, minLength, maxLength, pattern, minItems, maxItems, uniqueItems, minProperties and maxProperties.

AuthBoundary's `SchemaModel` groups these values in `Map<String, Object> constraints`, so this helper puts each non-null getter value into that map.

This is not every JSON Schema constraint. Exclusive bounds, contains-related constraints and other OpenAPI 3.1/JSON Schema keywords are not included in the current model/method.

### `populateComponentSchemas(...)`

`components.schemas` is a map: schema component name -> Swagger Schema object. The method iterates through the map and calls `populateSchema(name, schema)` for every entry.

The map is initialized even when there are no components, so consumers receive an empty map rather than a null field.

### `resolveRequestBody(...)`

A request body can be inline or a reference such as:

```yaml
$ref: '#/components/requestBodies/UserPayload'
```

The method looks up `UserPayload` in `components.requestBodies`. It uses the same cycle detection and missing-component checks as parameter resolution.

### `populateRequestBody(...)`

After resolution, it copies the `required` flag and converts `content` into AuthBoundary's media-type map.

The current `RequestBodyModel` does not store the request body's description or original `$ref`. Its primitive `boolean req` also cannot distinguish an omitted `required` field from explicit `false`.

### `populateContent(...)`

Swagger `Content` behaves like a map of media type name -> `MediaType` object. The map key is the media type string (for example, `application/json`); it is not retrieved from a getter on the MediaType object.

This method iterates through Content and calls `populateMediaType()` for each media type.

### `populateMediaType(...)`

Copies the media type name and converts its Schema through the shared recursive `populateSchema()` method.

It also collects a simple example value. The Swagger `examples` map contains `Example` objects, not raw values, so the method reads `getValue()` or `getExternalValue()`.

The current `MediaTypeModel` cannot preserve the full Example object (summary, description, reference) or MediaType encoding information. Those are known model gaps.

### `resolveResponse(...)`, `populateResponse(...)` and `populateResponses(...)`

Responses are a map of status code -> ApiResponse. A response may be inline or reference a reusable component:

```yaml
$ref: '#/components/responses/UserNotFound'
```

`resolveResponse()` looks up the referenced object. `populateResponse()` converts one resolved response. `populateResponses()` iterates over every response status code and builds the destination map.

The current `ApiResponseModel` stores status code, description and content. It does not store response headers, links or the original reference.

### `populateSecurityScheme(...)` and `populateSecuritySchemes(...)`

`components.securitySchemes` is a map of scheme name -> SecurityScheme. The map key is the scheme name (for example, `bearerAuth`). `SecurityScheme.getName()` is different: it is used for the API-key parameter name.

The methods copy the fields currently represented by `SecuritySchemeModel`: scheme name, type, HTTP scheme, bearer format, API-key parameter name and location.

OAuth2 flows, scopes metadata, OpenID Connect URL and mutual TLS-specific information are not represented by the current destination model.

### `populateSecurityRequirement(...)` and `populateSecurityRequirements(...)`

A SecurityRequirement maps a security scheme name to its required scope list. The destination model stores this as `Map<String, List<String>>`.

The outer list of SecurityRequirement objects must be retained. It represents alternatives (OR); multiple schemes inside one requirement are combined (AND). Do not flatten the outer list into one map.

### `populateGlobalSecurity(...)`

`globalSecurityDeclared` records whether the root `security` property was present (`getSecurity() != null`). An explicitly empty list means security is disabled globally; a null list means no global definition was provided.

Operation-level security is stored separately. Effective security (operation override vs global inheritance) belongs in a later analysis step, not in the basic conversion step.

## 3. Why the first basic population worked and then the problems appeared

Basic assignments work for scalar values:

```java
inventory.setTitle(openAPI.getInfo().getTitle());
```

The later cases failed or lost data for different reasons:

1. **Nested object:** `operation.getRequestBody()` returns a Swagger RequestBody, not your RequestBodyModel. A conversion method is required.
2. **Collection:** `getPaths()` is a collection/map of paths, so every entry must be iterated.
3. **Nested collection:** each PathItem contains multiple HTTP operations, so another iteration is required.
4. **Reusable component:** a `$ref` object may not expose the referenced object's fields directly. Resolve it against the correct Components map first.
5. **Recursive schema:** properties/items/composition contain more Schema objects. A recursive conversion method is needed.
6. **Different map key and value:** Content uses the media type string as a map key and MediaType as its value; the string is obtained from the key.
7. **Null versus empty:** a null security list and an empty security list have different meanings. Primitive booleans can also lose the distinction between absent and false.
8. **Reference cycles:** blindly following references can loop forever, so each resolver tracks visited references.
9. **Missing components:** a reference cannot be looked up if the document has no Components object or the relevant component map.

## 4. What this corrected file does NOT solve yet

These are deliberately documented as remaining work rather than silently claimed as fixed:

1. **Controller integration:** `FetchOpenAPIDocs` must call `PopulationService` and return the resulting `ApiInventory`. The corrected service alone does not edit the controller.
2. **Parser diagnostics:** `OpenAPIDocumentReader` currently returns only `OpenAPI`; this discards `SwaggerParseResult.getMessages()`. Therefore `ApiInventory.parserDiag` cannot be populated from this service yet.
3. **External references:** only local references under `#/components/...` are supported by these resolver methods. Remote and relative references are not fetched. Do not enable unrestricted external reference resolution for untrusted input.
4. **PathItem references:** `$ref` on a PathItem is not resolved here.
5. **Schema reference expansion:** Schema `$ref` values are preserved as strings; they are not expanded. A later lookup/resolution stage is needed when analysis needs the target schema.
6. **Other reference types:** headers, examples, links, callbacks, security-scheme references and other OpenAPI reference-bearing objects are not comprehensively handled.
7. **Parameter completeness:** `ApiParameter` does not store content, style, explode or the original `$ref`.
8. **Request-body completeness:** `RequestBodyModel` does not store description or `$ref`; `boolean req` loses absent-versus-false.
9. **Response completeness:** `ApiResponseModel` does not store headers, links or `$ref`.
10. **Media-type completeness:** `MediaTypeModel` does not preserve full Example metadata or encoding.
11. **Schema completeness:** `SchemaModel` does not represent `additionalProperties`, OpenAPI 3.1 multiple types, `not`, discriminator and several JSON Schema keywords. The current constraints map is only a selected subset.
12. **Security-scheme completeness:** OAuth2 flows, OpenID Connect URL and some security details are not stored.
13. **Server inheritance:** only root-level servers are copied into `ApiInventory.serverUrl`. Path-level and operation-level server overrides are not modelled. Server variables are not expanded.
14. **SSRF protection:** the URL reader must restrict destinations, validate resolved IPs, handle redirects safely, set timeouts and response-size limits, and constrain external reference fetching before being exposed to untrusted users.
15. **Build/test verification:** this file has not been compiled or run against the local repository in this environment. Run the repository's Maven wrapper and add focused tests before treating it as verified.

## 5. Recommended study order

1. Read `populateVar()` and `populateInventory()`; identify scalar copying.
2. Read `populateOperations()`; trace `Paths -> PathItem -> Operation` in the debugger.
3. Study `getMergedParameters()` and `resolveParameter()` with one inline parameter and one `$ref` parameter.
4. Study `extractComponentName()` with `UserId`, `Some~1Name` and a missing component.
5. Study `populateSchema()` with a nested object and array. Trace each recursive call.
6. Study `populateContent()` and `populateMediaType()` with JSON and XML content.
7. Study RequestBody and Response resolution.
8. Study the difference between `SecurityScheme` and `SecurityRequirement`, then test global and operation-level security.
9. Only after that, implement the remaining model fields listed above.

## 6. Test cases to create

At minimum, test these cases independently:

- One path with GET and POST produces two operations.
- One path-level parameter is inherited by its operations.
- An operation-level parameter overrides the matching path-level parameter.
- Two different parameter references resolve without overwriting each other.
- A missing reference produces a clear failure.
- A circular parameter/requestBody/response reference is detected.
- A nested object schema populates nested `properties`.
- An array schema populates `items`.
- A schema `$ref` is preserved in `SchemaModel.reference`.
- `allOf`, `oneOf` and `anyOf` each populate their respective lists.
- Multiple media types produce separate MediaTypeModel entries.
- Global security and operation-level empty security remain distinguishable.

## 7. Commands to verify locally

From the repository root:

```bash
./mvnw -q -DskipTests compile
```

Then run tests:

```bash
./mvnw test
```

If compilation fails, fix the first compiler error before changing other code. Do not assume a method exists in the resolved Swagger model version merely because it appears in documentation for a different version.
