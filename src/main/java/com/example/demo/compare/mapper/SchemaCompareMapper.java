package com.example.demo.compare.mapper;

import com.example.demo.compare.model.ColumnInfo;
import com.example.demo.compare.model.IndexRow;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface SchemaCompareMapper {
    List<String> listTables(@Param("schema") String schema);

    List<ColumnInfo> listColumns(@Param("schema") String schema);

    List<IndexRow> listIndexes(@Param("schema") String schema);
}
