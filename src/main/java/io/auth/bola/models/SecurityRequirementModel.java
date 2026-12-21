package io.auth.bola.models;

import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.Map;

@Getter
@Setter
public class SecurityRequirementModel {
    private Map<String , List<String>> type;
}
