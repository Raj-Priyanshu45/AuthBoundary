package io.auth.bola.mapper;

import io.auth.bola.models.MediaTypeModel;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ContentMapper {

    private final SchemaMapper schemaMapper;

    Map<String, MediaTypeModel> populateContent(Content content) {

        Map<String, MediaTypeModel> mappedContent = new LinkedHashMap<>();
        if (content == null) {
            return mappedContent;
        }

        content.forEach((mediaTypeName, mediaType) -> {
            if (mediaType != null) {
                mappedContent.put(
                        mediaTypeName,
                        populateMediaType(mediaTypeName, mediaType)
                );
            }
        });

        return mappedContent;
    }

    private MediaTypeModel populateMediaType(String mediaTypeName, MediaType swaggerMediaType) {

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

                if (example.getValue() != null) {
                    examples.put(name, schemaMapper.plain(example.getValue()));
                } else if (example.getExternalValue() != null) {
                    examples.put(name, example.getExternalValue());
                }
            });
        }

        mediaTypeModel.setExamples(examples);
        return mediaTypeModel;
    }
}
