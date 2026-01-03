package com.example.demo.compare.model;

import lombok.Data;

@Data
public class IndexRow {
    private String tableName;
    private String indexName;
    private Integer seqInIndex;
    private String columnName;
    private String indexType;
    private Integer nonUnique;
}
