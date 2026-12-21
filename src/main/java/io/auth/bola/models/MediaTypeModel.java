package io.auth.bola.models;

import lombok.Getter;
import lombok.Setter;

import java.util.Map;

@Getter
@Setter
public class MediaTypeModel {
    //defines which type of content is coming up JSON , XML or form data
    private String mediaType;
    //defines the schema connected with opr
    private SchemaModel schema;
    //a prebuild examples
    private Map<String , Object> examples;
}
