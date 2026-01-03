package com.example.demo.compare.service;

import com.example.demo.compare.datasource.DataSourceContextHolder;
import com.example.demo.compare.mapper.SchemaCompareMapper;
import com.example.demo.compare.model.ChangeType;
import com.example.demo.compare.model.ColumnDiff;
import com.example.demo.compare.model.ColumnInfo;
import com.example.demo.compare.model.CompareRequest;
import com.example.demo.compare.model.CompareResponse;
import com.example.demo.compare.model.IndexDiff;
import com.example.demo.compare.model.IndexRow;
import com.example.demo.compare.model.TableDiff;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Service
@RequiredArgsConstructor
public class SchemaCompareService {
    private final SchemaCompareMapper schemaCompareMapper;
    @Qualifier("schemaCompareExecutor")
    private final Executor schemaCompareExecutor;

    public CompareResponse compare(CompareRequest request) {
        CompletableFuture<SchemaSnapshot> sourceFuture = CompletableFuture.supplyAsync(
                () -> loadSnapshot(request.getSourceDataSource(), request.getSourceDatabase()),
                schemaCompareExecutor
        );
        CompletableFuture<SchemaSnapshot> targetFuture = CompletableFuture.supplyAsync(
                () -> loadSnapshot(request.getTargetDataSource(), request.getTargetDatabase()),
                schemaCompareExecutor
        );
        CompletableFuture.allOf(sourceFuture, targetFuture).join();
        SchemaSnapshot source = sourceFuture.join();
        SchemaSnapshot target = targetFuture.join();

        Set<String> sourceTables = new TreeSet<>(source.tables.keySet());
        Set<String> targetTables = new TreeSet<>(target.tables.keySet());

        List<String> addedTables = new ArrayList<>();
        List<String> removedTables = new ArrayList<>();
        for (String table : targetTables) {
            if (!sourceTables.contains(table)) {
                addedTables.add(table);
            }
        }
        for (String table : sourceTables) {
            if (!targetTables.contains(table)) {
                removedTables.add(table);
            }
        }

        List<TableDiff> modifiedTables = new ArrayList<>();
        Set<String> commonTables = new TreeSet<>(sourceTables);
        commonTables.retainAll(targetTables);
        for (String tableName : commonTables) {
            TableSnapshot sourceTable = source.tables.get(tableName);
            TableSnapshot targetTable = target.tables.get(tableName);
            TableDiff diff = compareTable(tableName, sourceTable, targetTable);
            if (!diff.getColumnDiffs().isEmpty() || !diff.getIndexDiffs().isEmpty()
                    || !Objects.equals(diff.getSourceColumnCount(), diff.getTargetColumnCount())) {
                modifiedTables.add(diff);
            }
        }

        CompareResponse response = new CompareResponse();
        response.setSourceDatabase(request.getSourceDatabase());
        response.setTargetDatabase(request.getTargetDatabase());
        response.setAddedTables(addedTables);
        response.setRemovedTables(removedTables);
        response.setModifiedTables(modifiedTables);
        return response;
    }

    private SchemaSnapshot loadSnapshot(String dataSourceName, String schema) {
        DataSourceContextHolder.setDataSourceName(dataSourceName);
        try {
            List<String> tables = schemaCompareMapper.listTables(schema);
            List<ColumnInfo> columns = schemaCompareMapper.listColumns(schema);
            List<IndexRow> indexes = schemaCompareMapper.listIndexes(schema);
            return buildSnapshot(tables, columns, indexes);
        } finally {
            DataSourceContextHolder.clear();
        }
    }

    private SchemaSnapshot buildSnapshot(List<String> tableNames,
                                         List<ColumnInfo> columns,
                                         List<IndexRow> indexes) {
        Map<String, TableSnapshot> tables = new HashMap<>();
        for (String tableName : tableNames) {
            tables.put(tableName, new TableSnapshot());
        }
        for (ColumnInfo column : columns) {
            TableSnapshot table = tables.computeIfAbsent(column.getTableName(), ignored -> new TableSnapshot());
            table.columns.put(column.getColumnName(), column);
        }
        for (IndexRow row : indexes) {
            TableSnapshot table = tables.computeIfAbsent(row.getTableName(), ignored -> new TableSnapshot());
            IndexSnapshot snapshot = table.indexes.computeIfAbsent(row.getIndexName(), ignored -> new IndexSnapshot());
            snapshot.indexName = row.getIndexName();
            snapshot.indexType = row.getIndexType();
            snapshot.unique = row.getNonUnique() != null && row.getNonUnique() == 0;
            if (row.getSeqInIndex() != null) {
                int idx = row.getSeqInIndex() - 1;
                while (snapshot.columns.size() <= idx) {
                    snapshot.columns.add(null);
                }
                snapshot.columns.set(idx, row.getColumnName());
            }
        }
        return new SchemaSnapshot(tables);
    }

    private TableDiff compareTable(String tableName, TableSnapshot sourceTable, TableSnapshot targetTable) {
        TableDiff diff = new TableDiff();
        diff.setTableName(tableName);
        diff.setSourceColumnCount(sourceTable.columns.size());
        diff.setTargetColumnCount(targetTable.columns.size());

        Set<String> allColumns = new TreeSet<>();
        allColumns.addAll(sourceTable.columns.keySet());
        allColumns.addAll(targetTable.columns.keySet());
        for (String columnName : allColumns) {
            ColumnInfo sourceColumn = sourceTable.columns.get(columnName);
            ColumnInfo targetColumn = targetTable.columns.get(columnName);
            ColumnDiff columnDiff = buildColumnDiff(columnName, sourceColumn, targetColumn);
            if (columnDiff != null) {
                diff.getColumnDiffs().add(columnDiff);
            }
        }

        Set<String> allIndexes = new TreeSet<>();
        allIndexes.addAll(sourceTable.indexes.keySet());
        allIndexes.addAll(targetTable.indexes.keySet());
        for (String indexName : allIndexes) {
            IndexSnapshot sourceIndex = sourceTable.indexes.get(indexName);
            IndexSnapshot targetIndex = targetTable.indexes.get(indexName);
            IndexDiff indexDiff = buildIndexDiff(indexName, sourceIndex, targetIndex);
            if (indexDiff != null) {
                diff.getIndexDiffs().add(indexDiff);
            }
        }

        return diff;
    }

    private ColumnDiff buildColumnDiff(String columnName, ColumnInfo sourceColumn, ColumnInfo targetColumn) {
        if (sourceColumn == null && targetColumn == null) {
            return null;
        }
        ColumnDiff diff = new ColumnDiff();
        diff.setColumnName(columnName);
        if (sourceColumn == null) {
            diff.setChangeType(ChangeType.ADDED);
            diff.setTargetColumnType(targetColumn.getColumnType());
            diff.setTargetCharset(targetColumn.getCharacterSetName());
            diff.setTargetCollation(targetColumn.getCollationName());
            return diff;
        }
        if (targetColumn == null) {
            diff.setChangeType(ChangeType.REMOVED);
            diff.setSourceColumnType(sourceColumn.getColumnType());
            diff.setSourceCharset(sourceColumn.getCharacterSetName());
            diff.setSourceCollation(sourceColumn.getCollationName());
            return diff;
        }
        boolean changed = false;
        if (!Objects.equals(sourceColumn.getColumnType(), targetColumn.getColumnType())) {
            changed = true;
        }
        if (!Objects.equals(sourceColumn.getCharacterSetName(), targetColumn.getCharacterSetName())) {
            changed = true;
        }
        if (!Objects.equals(sourceColumn.getCollationName(), targetColumn.getCollationName())) {
            changed = true;
        }
        if (!changed) {
            return null;
        }
        diff.setChangeType(ChangeType.MODIFIED);
        diff.setSourceColumnType(sourceColumn.getColumnType());
        diff.setTargetColumnType(targetColumn.getColumnType());
        diff.setSourceCharset(sourceColumn.getCharacterSetName());
        diff.setTargetCharset(targetColumn.getCharacterSetName());
        diff.setSourceCollation(sourceColumn.getCollationName());
        diff.setTargetCollation(targetColumn.getCollationName());
        return diff;
    }

    private IndexDiff buildIndexDiff(String indexName, IndexSnapshot sourceIndex, IndexSnapshot targetIndex) {
        if (sourceIndex == null && targetIndex == null) {
            return null;
        }
        IndexDiff diff = new IndexDiff();
        diff.setIndexName(indexName);
        if (sourceIndex == null) {
            diff.setChangeType(ChangeType.ADDED);
            diff.setTargetIndexType(targetIndex.indexType);
            diff.setTargetUnique(targetIndex.unique);
            diff.setTargetColumns(cleanColumns(targetIndex.columns));
            return diff;
        }
        if (targetIndex == null) {
            diff.setChangeType(ChangeType.REMOVED);
            diff.setSourceIndexType(sourceIndex.indexType);
            diff.setSourceUnique(sourceIndex.unique);
            diff.setSourceColumns(cleanColumns(sourceIndex.columns));
            return diff;
        }
        boolean changed = false;
        if (!Objects.equals(sourceIndex.indexType, targetIndex.indexType)) {
            changed = true;
        }
        if (!Objects.equals(sourceIndex.unique, targetIndex.unique)) {
            changed = true;
        }
        List<String> sourceCols = cleanColumns(sourceIndex.columns);
        List<String> targetCols = cleanColumns(targetIndex.columns);
        if (!Objects.equals(sourceCols, targetCols)) {
            changed = true;
        }
        if (!changed) {
            return null;
        }
        diff.setChangeType(ChangeType.MODIFIED);
        diff.setSourceIndexType(sourceIndex.indexType);
        diff.setTargetIndexType(targetIndex.indexType);
        diff.setSourceUnique(sourceIndex.unique);
        diff.setTargetUnique(targetIndex.unique);
        diff.setSourceColumns(sourceCols);
        diff.setTargetColumns(targetCols);
        return diff;
    }

    private List<String> cleanColumns(List<String> columns) {
        if (columns == null || columns.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> cleaned = new ArrayList<>();
        for (String column : columns) {
            if (column != null) {
                cleaned.add(column);
            }
        }
        return cleaned;
    }

    private static final class SchemaSnapshot {
        private final Map<String, TableSnapshot> tables;

        private SchemaSnapshot(Map<String, TableSnapshot> tables) {
            this.tables = tables;
        }
    }

    private static final class TableSnapshot {
        private final Map<String, ColumnInfo> columns = new HashMap<>();
        private final Map<String, IndexSnapshot> indexes = new HashMap<>();
    }

    private static final class IndexSnapshot {
        private String indexName;
        private String indexType;
        private Boolean unique;
        private final List<String> columns = new ArrayList<>();
    }
}
