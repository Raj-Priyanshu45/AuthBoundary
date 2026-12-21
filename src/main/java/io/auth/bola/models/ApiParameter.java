package io.auth.bola.models;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ApiParameter {
    //for identifying the name
    private String name;
    //defining where it should go path var , query , header or cookie
    private String location;
    //defines it is required or not
    private boolean required;
    //providing detail about it's use
    private String desc;
    //defining the schema
    private SchemaModel schema;
}
