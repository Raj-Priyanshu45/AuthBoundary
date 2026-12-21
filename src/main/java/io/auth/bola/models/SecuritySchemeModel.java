package io.auth.bola.models;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SecuritySchemeModel {
    private String name;
    private String type;
    private String schema;
    private String bearerFormat;
    private String parameterName;
    private String parameterLoc;
}
