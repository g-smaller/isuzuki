package com.isuzuki.jdbc.datasources;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

/**
 * @author : Guo QuanYing (guoquanying@cmvalue.com)
 * @date : 2023/9/15
 * @description :
 */
@ConfigurationProperties(prefix = MapMultipleDataSourceProperties.PREFIX)
public class MapMultipleDataSourceProperties {
    public static final String PREFIX = "isuzuki.datasources";

    private boolean enable;

    private Map<String, MultipleDataSourceProperties> multipleDataSource;

    public boolean isEnable() {
        return enable;
    }

    public void setEnable(boolean enable) {
        this.enable = enable;
    }

    public Map<String, MultipleDataSourceProperties> getMultipleDataSource() {
        return multipleDataSource;
    }

    public void setMultipleDataSource(Map<String, MultipleDataSourceProperties> multipleDataSource) {
        this.multipleDataSource = multipleDataSource;
    }
}
