package com.example.demo.compare.model;

import lombok.Data;

@Data
public class ColumnInfo {
    private String tableName;
    private String columnName;
    private String dataType;
    private String columnType;
    private String characterSetName;
    private String collationName;
    private Integer ordinalPosition;
}
