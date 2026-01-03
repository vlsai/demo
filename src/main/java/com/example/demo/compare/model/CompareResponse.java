package com.example.demo.compare.model;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class CompareResponse {
    private String sourceDatabase;
    private String targetDatabase;
    private List<String> addedTables = new ArrayList<>();
    private List<String> removedTables = new ArrayList<>();
    private List<TableDiff> modifiedTables = new ArrayList<>();
}
