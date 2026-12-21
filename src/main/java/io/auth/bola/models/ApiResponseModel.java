package io.auth.bola.models;

import lombok.Getter;
import lombok.Setter;

import java.util.Map;

@Getter
@Setter
public class ApiResponseModel {
    //catches the status code
    private String statusCode;
    //provides the desc coming from exp and both controller
    private String desc;
    //stores the coming content
    private Map<String , MediaTypeModel> content;
}
