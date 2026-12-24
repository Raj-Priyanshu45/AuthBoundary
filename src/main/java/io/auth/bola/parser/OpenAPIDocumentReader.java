package io.auth.bola.parser;

import io.swagger.parser.OpenAPIParser;
import io.swagger.v3.parser.core.models.ParseOptions;
import io.swagger.v3.parser.core.models.SwaggerParseResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class OpenAPIDocumentReader {

    private final SafeDocumentFetcher fetcher;

    public ParsedDocument getSwaggerParserResultViaUri(String uri) {
        return read(fetcher.fetch(uri));
    }

    public ParsedDocument getSwaggerParserResultViaFile(MultipartFile file) throws IOException {
        return read(new String(file.getBytes(), StandardCharsets.UTF_8));
    }

    public ParsedDocument read(String content) {
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Document is empty");
        }

        SwaggerParseResult result =
                new OpenAPIParser().readContents(content, null, new ParseOptions());

        if (result == null) {
            throw new IllegalArgumentException("Unable to parse OpenAPI document");
        }

        List<String> diagnostics = result.getMessages() == null
                ? new ArrayList<>()
                : new ArrayList<>(result.getMessages());

        if (result.getOpenAPI() == null) {
            throw new IllegalArgumentException(
                    "Unable to parse OpenAPI document: " + String.join("; ", diagnostics));
        }

        return new ParsedDocument(result.getOpenAPI(), diagnostics);
    }
}
