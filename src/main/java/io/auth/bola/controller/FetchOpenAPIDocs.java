package io.auth.bola.controller;

import io.auth.bola.dtos.request.DocsPath;
import io.auth.bola.parser.OpenAPIDocumentReader;
import io.auth.bola.service.PopulationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1")
public class FetchOpenAPIDocs {

    private final PopulationService populationService;


    //for accessing OpenAPI docs via taget uri
    @PostMapping("/url")
    public ResponseEntity<?> getOpenDocsURI(@RequestBody DocsPath path) {
        return ResponseEntity.accepted().build();
    }

    //accepting the docs file via front end or other tools
    @PostMapping("/file")
    public ResponseEntity<?> acceptOpenAPIDocs(@RequestParam("file")
                                               MultipartFile file){
        return ResponseEntity.accepted().build();
    }
}
