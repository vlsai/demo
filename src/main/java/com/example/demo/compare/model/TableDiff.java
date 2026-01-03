package com.example.demo.compare.model;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class TableDiff {
    private String tableName;
    private Integer sourceColumnCount;
    private Integer targetColumnCount;
    private List<ColumnDiff> columnDiffs = new ArrayList<>();
    private List<IndexDiff> indexDiffs = new ArrayList<>();
}
