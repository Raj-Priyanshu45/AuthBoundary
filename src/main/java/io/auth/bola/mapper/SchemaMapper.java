package io.auth.bola.mapper;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.auth.bola.models.SchemaModel;
import io.swagger.v3.oas.models.media.Schema;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class SchemaMapper {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public SchemaModel populateSchema(String name, Schema<?> swaggerSchema) {

        if (swaggerSchema == null) {
            return null;
        }

        SchemaModel schemaModel = new SchemaModel();

        schemaModel.setName(name);
        schemaModel.setReference(swaggerSchema.get$ref());
        populateTypes(swaggerSchema, schemaModel);
        schemaModel.setFormat(swaggerSchema.getFormat());
        schemaModel.setDescription(swaggerSchema.getDescription());
        schemaModel.setReadOnly(swaggerSchema.getReadOnly());
        schemaModel.setWriteOnly(swaggerSchema.getWriteOnly());

        if (swaggerSchema.getRequired() != null) {
            schemaModel.setRequiredProperties(
                    new LinkedHashSet<>(swaggerSchema.getRequired())
            );
        }

        if (swaggerSchema.getEnum() != null) {
            List<Object> enumValues = new ArrayList<>();
            for (Object value : swaggerSchema.getEnum()) {
                enumValues.add(plain(value));
            }
            schemaModel.setEnumValues(enumValues);
        }

        schemaModel.setExample(plain(swaggerSchema.getExample()));
        schemaModel.setDefaultValue(plain(swaggerSchema.getDefault()));

        if (swaggerSchema.getProperties() != null) {
            Map<String, SchemaModel> properties = new LinkedHashMap<>();
            swaggerSchema.getProperties().forEach((propertyName, propertySchema) ->
                    properties.put(
                            propertyName,
                            populateSchema(propertyName, propertySchema)
                    )
            );
            schemaModel.setProperties(properties);
        }

        if (swaggerSchema.getItems() != null) {
            schemaModel.setItems(populateSchema(null, swaggerSchema.getItems()));
        }

        populateConstraints(swaggerSchema, schemaModel);

        if (swaggerSchema.getAllOf() != null) {
            schemaModel.setAllOf(populateSchemaList(swaggerSchema.getAllOf()));
        }

        if (swaggerSchema.getOneOf() != null) {
            schemaModel.setOneOf(populateSchemaList(swaggerSchema.getOneOf()));
        }

        if (swaggerSchema.getAnyOf() != null) {
            schemaModel.setAnyOf(populateSchemaList(swaggerSchema.getAnyOf()));
        }

        return schemaModel;
    }

    private List<SchemaModel> populateSchemaList(List<Schema> swaggerSchemas) {

        List<SchemaModel> schemaModels = new ArrayList<>();
        if (swaggerSchemas == null) {
            return schemaModels;
        }

        for (Schema<?> schema : swaggerSchemas) {
            schemaModels.add(populateSchema(null, schema));
        }

        return schemaModels;
    }

    private void populateConstraints(Schema<?> swaggerSchema, SchemaModel schemaModel) {

        Map<String, Object> constraints = new LinkedHashMap<>();

        if (swaggerSchema.getMinimum() != null) {
            constraints.put("minimum", swaggerSchema.getMinimum());
        }
        if (swaggerSchema.getMaximum() != null) {
            constraints.put("maximum", swaggerSchema.getMaximum());
        }
        if (swaggerSchema.getExclusiveMinimum() != null) {
            constraints.put("exclusiveMinimum", swaggerSchema.getExclusiveMinimum());
        }
        if (swaggerSchema.getExclusiveMaximum() != null) {
            constraints.put("exclusiveMaximum", swaggerSchema.getExclusiveMaximum());
        }
        if (swaggerSchema.getExclusiveMinimumValue() != null) {
            constraints.put("exclusiveMinimum", swaggerSchema.getExclusiveMinimumValue());
        }
        if (swaggerSchema.getExclusiveMaximumValue() != null) {
            constraints.put("exclusiveMaximum", swaggerSchema.getExclusiveMaximumValue());
        }
        if (swaggerSchema.getMultipleOf() != null) {
            constraints.put("multipleOf", swaggerSchema.getMultipleOf());
        }
        if (swaggerSchema.getMinLength() != null) {
            constraints.put("minLength", swaggerSchema.getMinLength());
        }
        if (swaggerSchema.getMaxLength() != null) {
            constraints.put("maxLength", swaggerSchema.getMaxLength());
        }
        if (swaggerSchema.getPattern() != null) {
            constraints.put("pattern", swaggerSchema.getPattern());
        }
        if (swaggerSchema.getMinItems() != null) {
            constraints.put("minItems", swaggerSchema.getMinItems());
        }
        if (swaggerSchema.getMaxItems() != null) {
            constraints.put("maxItems", swaggerSchema.getMaxItems());
        }
        if (swaggerSchema.getUniqueItems() != null) {
            constraints.put("uniqueItems", swaggerSchema.getUniqueItems());
        }
        if (swaggerSchema.getMinProperties() != null) {
            constraints.put("minProperties", swaggerSchema.getMinProperties());
        }
        if (swaggerSchema.getMaxProperties() != null) {
            constraints.put("maxProperties", swaggerSchema.getMaxProperties());
        }

        schemaModel.setConstraints(constraints);
    }

    private void populateTypes(Schema<?> swaggerSchema, SchemaModel schemaModel) {

        Set<String> types = new LinkedHashSet<>();
        Boolean nullable = swaggerSchema.getNullable();

        if (swaggerSchema.getType() != null) {
            types.add(swaggerSchema.getType());
        }
        if (swaggerSchema.getTypes() != null) {
            types.addAll(swaggerSchema.getTypes());
        }
        if (types.remove("null")) {
            nullable = true;
        }

        schemaModel.setTypes(types);
        schemaModel.setNullable(nullable);
    }

    Object plain(Object value) {
        return value instanceof JsonNode node
                ? MAPPER.convertValue(node, Object.class)
                : value;
    }
}
