package com.example.demo.compare.controller;

import com.example.demo.compare.model.CompareRequest;
import com.example.demo.compare.model.CompareResponse;
import com.example.demo.compare.service.SchemaCompareService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/schema")
@RequiredArgsConstructor
public class SchemaCompareController {
    private final SchemaCompareService schemaCompareService;

    @PostMapping("/compare")
    public CompareResponse compare(@RequestBody CompareRequest request) {
        return schemaCompareService.compare(request);
    }
}
