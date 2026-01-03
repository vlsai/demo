package com.example.demo.compare.datasource;

public final class DataSourceContextHolder {
    private static final ThreadLocal<String> CONTEXT = new ThreadLocal<>();

    private DataSourceContextHolder() {
    }

    public static void setDataSourceName(String dataSourceName) {
        CONTEXT.set(dataSourceName);
    }

    public static String getDataSourceName() {
        return CONTEXT.get();
    }

    public static void clear() {
        CONTEXT.remove();
    }
}
