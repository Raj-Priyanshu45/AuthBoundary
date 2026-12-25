package io.auth.bola.mapper;

import io.auth.bola.models.MediaTypeModel;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ContentMapper {

    private final SchemaMapper schemaMapper;
    private final ReferenceResolver referenceResolver;

    Map<String, MediaTypeModel> populateContent(
            Content content,
            OpenAPI openAPI,
            List<String> diagnostics) {

        Map<String, MediaTypeModel> mappedContent = new LinkedHashMap<>();
        if (content == null) {
            return mappedContent;
        }

        content.forEach((mediaTypeName, mediaType) -> {
            if (mediaType != null) {
                mappedContent.put(
                        mediaTypeName,
                        populateMediaType(mediaTypeName, mediaType, openAPI, diagnostics)
                );
            }
        });

        return mappedContent;
    }

    private MediaTypeModel populateMediaType(
            String mediaTypeName,
            MediaType swaggerMediaType,
            OpenAPI openAPI,
            List<String> diagnostics) {

        MediaTypeModel mediaTypeModel = new MediaTypeModel();
        mediaTypeModel.setMediaType(mediaTypeName);
        mediaTypeModel.setSchema(schemaMapper.populateSchema(null, swaggerMediaType.getSchema()));

        Map<String, Object> examples = new LinkedHashMap<>();

        if (swaggerMediaType.getExample() != null) {
            examples.put("default", schemaMapper.plain(swaggerMediaType.getExample()));
        }

        if (swaggerMediaType.getExamples() != null) {
            swaggerMediaType.getExamples().forEach((name, example) -> {
                if (example == null) {
                    return;
                }

                Example resolved = referenceResolver.resolveExample(
                        example, openAPI, diagnostics
                );
                if (resolved.getValue() != null) {
                    examples.put(name, schemaMapper.plain(resolved.getValue()));
                } else if (resolved.getExternalValue() != null) {
                    examples.put(name, resolved.getExternalValue());
                } else if (resolved.get$ref() != null) {
                    examples.put(name, resolved.get$ref());
                }
            });
        }

        mediaTypeModel.setExamples(examples);
        return mediaTypeModel;
    }
}
