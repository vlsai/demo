package com.example.demo.compare.model;

import lombok.Data;

@Data
public class CompareRequest {
    private String sourceDataSource;
    private String sourceDatabase;
    private String targetDataSource;
    private String targetDatabase;
}
