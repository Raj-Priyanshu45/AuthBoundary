package io.auth.bola.models;

import lombok.Getter;
import lombok.Setter;

import java.util.Map;

@Getter
@Setter
public class RequestBodyModel {
    //defines field is req or not
    private boolean req;
    //states the content as it should accept all JSON , XML and form data so map
    private Map<String , MediaTypeModel> content;
}
