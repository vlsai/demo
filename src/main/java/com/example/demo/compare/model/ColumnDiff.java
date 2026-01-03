package com.example.demo.compare.model;

import lombok.Data;

@Data
public class ColumnDiff {
    private String columnName;
    private ChangeType changeType;
    private String sourceColumnType;
    private String targetColumnType;
    private String sourceCharset;
    private String targetCharset;
    private String sourceCollation;
    private String targetCollation;
}
