package io.auth.bola.parser;

import io.swagger.v3.oas.models.OpenAPI;

import java.util.List;

public record ParsedDocument(OpenAPI openAPI, List<String> diagnostics) {
}
