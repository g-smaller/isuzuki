package com.isuzuki.jdbc.datasources;


import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;

import java.util.List;

/**
 * @author : Guo QuanYing (guoquanying@cmvalue.com)
 * @date : 2024/3/21
 * @description :
 */
public class MultipleDataSourceProperties extends DataSourceProperties {

    private List<String> includePatterns;

    public List<String> getIncludePatterns() {
        return includePatterns;
    }

    public void setIncludePatterns(List<String> includePatterns) {
        this.includePatterns = includePatterns;
    }
}
