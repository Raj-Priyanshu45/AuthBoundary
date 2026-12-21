package io.auth.bola.models;

import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Getter
@Setter
public class SchemaModel {
    private String name;
    //helps in defining the reusable object so we can use the ref not actual obj
    private String reference;
    //defines the type of what came
    private String type;
    //if used
    private String format;
    // defines what type of things is happening
    private String description;
    private Boolean nullable;
    private Boolean readOnly;
    private Boolean writeOnly;

    private Map<String, SchemaModel> properties;
    private SchemaModel items;

    private Set<String> requiredProperties;
    private List<Object> enumValues;

    private Object example;
    private Object defaultValue;

    private Map<String, Object> constraints;

    private List<SchemaModel> allOf;
    private List<SchemaModel> oneOf;
    private List<SchemaModel> anyOf;
}
