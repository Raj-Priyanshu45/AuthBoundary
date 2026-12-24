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
    private Set<String> types;
    //it defines extra details about the var as email and those things
    private String format;
    // defines what type of things is happening
    private String description;
    //null is allowed or not
    private Boolean nullable;
    //field is modified by api and given no changes by client as id , created at
    private Boolean readOnly;
    //field is to be created and modified by client api does not do anything as password
    private Boolean writeOnly;
    //defines the prop of a model and map as it can contain sub
//    properties:
//      username:
//          type: string
//      address:
//          type: object
//          properties:
//              city:
//              type: string
//              pincode:
//                  type: integer
    // as username is the string and rest is the inner schema model
    private Map<String, SchemaModel> properties;
    //these define what are the actual type inside as array of string object and those
    private SchemaModel items;
    //defines which var is required
    private Set<String> requiredProperties;
    //defines the allowed values it accepts as ADMIN or USER something like that
    private List<Object> enumValues;
    //provide the example of value which can be accepted
    private Object example;
    //default value defined in the OpenAPI specs
    private Object defaultValue;
    //defines additional constraints as min length or max length
    private Map<String, Object> constraints;
    //instead of writing different schema we can combine two or more as
//    Employee:
//        allOf:
//            - type: object
//        properties:
//            name:
//                type: string
//            age:
//                type: integer
//
//        - type: object
//            properties:
//            employeeId:
//                type: integer
    //as you have some common field instead of mul field go with one mixed schema
    private List<SchemaModel> allOf;
    //it defines it should only choose one among them as we need card or upi not both
    private List<SchemaModel> oneOf;
    //allow one or more schema to match as while making payment we need one either email or phone
    private List<SchemaModel> anyOf;

}
