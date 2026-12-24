package io.auth.bola.parser;

import io.swagger.parser.OpenAPIParser;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.parser.core.models.ParseOptions;
import io.swagger.v3.parser.core.models.SwaggerParseResult;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
public class OpenAPIDocumentReader {

    public OpenAPI readDocument(SwaggerParseResult result) {

        if (result == null || result.getOpenAPI() == null) {
            throw new IllegalArgumentException(
                    "Unable to parse OpenAPI document"
            );
        }

        return result.getOpenAPI();
    }

    public OpenAPI getSwaggerParserResultViaUri(String uri) {
        return readDocument(new OpenAPIParser().readLocation(
                uri ,
                null ,
                new ParseOptions()
        ));
    }

    public OpenAPI getSwaggerParserResultViaFile (MultipartFile file) throws IOException {

        String content = new String(
                file.getBytes() ,
                StandardCharsets.UTF_8
        );

        return readDocument(
                new OpenAPIParser().readContents(
                        content ,
                        null ,
                        new ParseOptions()
                )
        );
    }
}
