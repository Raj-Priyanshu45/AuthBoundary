package io.auth.bola.controller;

import io.auth.bola.dtos.request.DocsPath;
import io.auth.bola.models.ApiInventory;
import io.auth.bola.parser.OpenAPIDocumentReader;
import io.auth.bola.service.PopulationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1")
public class FetchOpenAPIDocs {

    private final PopulationService populationService;


    //for accessing OpenAPI docs via taget uri
    @PostMapping("/url")
    public ResponseEntity<ApiInventory> getOpenDocsURI(
            @RequestBody DocsPath path) {

        ApiInventory inventory =
                populationService.getOpenApiByUrl(path.path());

        return ResponseEntity.ok(inventory);
    }


    //accepting the docs file via front end or other tools
    @PostMapping("/file")
    public ResponseEntity<ApiInventory> acceptOpenAPIDocs(
            @RequestParam("file") MultipartFile file)
            throws IOException {

        ApiInventory inventory =
                populationService.getOpenApiByFile(file);

        return ResponseEntity.ok(inventory);
    }
}
