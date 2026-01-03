package com.example.demo.compare.model;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class IndexDiff {
    private String indexName;
    private ChangeType changeType;
    private String sourceIndexType;
    private String targetIndexType;
    private Boolean sourceUnique;
    private Boolean targetUnique;
    private List<String> sourceColumns = new ArrayList<>();
    private List<String> targetColumns = new ArrayList<>();
}
