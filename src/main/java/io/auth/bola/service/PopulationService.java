package io.auth.bola.service;

import io.auth.bola.mapper.OperationMapper;
import io.auth.bola.mapper.SchemaMapper;
import io.auth.bola.mapper.SecurityMapper;
import io.auth.bola.models.*;
import io.auth.bola.parser.OpenAPIDocumentReader;
import io.auth.bola.parser.ParsedDocument;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.servers.Server;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PopulationService {

    private final OpenAPIDocumentReader parser;
    private final OperationMapper operationMapper;
    private final SchemaMapper schemaMapper;
    private final SecurityMapper securityMapper;

    public ApiInventory populateVar(OpenAPI openAPI) {

        if (openAPI == null) {
            throw new IllegalArgumentException("OpenAPI document cannot be null");
        }

        ApiInventory inventory = new ApiInventory();

        populateInventory(openAPI, inventory);
        operationMapper.populateOperations(openAPI, inventory);
        populateComponentSchemas(openAPI, inventory);
        securityMapper.populateSecuritySchemes(openAPI, inventory);
        securityMapper.populateGlobalSecurity(openAPI, inventory);

        return inventory;
    }

    public ApiInventory getOpenApiByUrl(String uri) {
        return populateFrom(parser.getSwaggerParserResultViaUri(uri));
    }

    public ApiInventory getOpenApiByFile(MultipartFile file) throws IOException {
        return populateFrom(parser.getSwaggerParserResultViaFile(file));
    }

    public ApiInventory populateFrom(ParsedDocument document) {
        ApiInventory inventory = populateVar(document.openAPI());
        inventory.getParserDiag().addAll(document.diagnostics());
        return inventory;
    }

    private void populateInventory(OpenAPI openAPI, ApiInventory inventory) {

        if (openAPI.getInfo() != null) {
            inventory.setTitle(openAPI.getInfo().getTitle());
            inventory.setApiVersion(openAPI.getInfo().getVersion());
        }

        inventory.setSpecificationVersion(openAPI.getOpenapi());

        List<String> serverUrls = new ArrayList<>();
        if (openAPI.getServers() != null) {
            for (Server server : openAPI.getServers()) {
                if (server != null && server.getUrl() != null) {
                    serverUrls.add(server.getUrl());
                }
            }
        }

        inventory.setServerUrl(serverUrls);
    }

    private void populateComponentSchemas(OpenAPI openAPI, ApiInventory inventory) {

        Map<String, SchemaModel> schemas = new LinkedHashMap<>();

        if (openAPI.getComponents() != null
                && openAPI.getComponents().getSchemas() != null) {

            openAPI.getComponents().getSchemas().forEach((name, schema) ->
                    schemas.put(name, schemaMapper.populateSchema(name, schema))
            );
        }

        inventory.setComponentSchema(schemas);
    }
}
