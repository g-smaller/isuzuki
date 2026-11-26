package com.isuzuki.jdbc.datasources.autoconfigure;

import com.isuzuki.jdbc.datasources.MultipleDataSource;
import com.isuzuki.jdbc.datasources.MultipleDataSourceConstants;
import com.isuzuki.jdbc.datasources.MapMultipleDataSourceProperties;
import com.isuzuki.jdbc.datasources.MultipleDataSourceProperties;
import com.isuzuki.jdbc.datasources.annotation.MultipleDataSourceLookup;
import com.isuzuki.jdbc.datasources.aop.MultipleDataSourceAnnotationAdvisor;
import com.isuzuki.jdbc.datasources.aop.DynamicDataSourceAnnotationInterceptor;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.aop.Pointcut;
import org.springframework.aop.support.ComposablePointcut;
import org.springframework.aop.support.JdkRegexpMethodPointcut;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.Ordered;

import javax.sql.DataSource;
import java.util.*;

/**
 * @author : 
 * @date : 2023/4/10
 * @description :
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = MapMultipleDataSourceProperties.PREFIX, name = "enable", havingValue = "true")
@EnableConfigurationProperties(MapMultipleDataSourceProperties.class)
@AutoConfigureAfter(value = {DataSourceAutoConfiguration.class})
public class MultipleDatasourceAutoConfiguration {

    @Autowired(required = false)
    private DataSource originDatasource;

    @Bean
    @ConditionalOnMissingBean
    public MultipleDataSourceAnnotationAdvisor multipleDataSourceAnnotationAdvisor(MapMultipleDataSourceProperties dynamicDataSourceProperties) {
        Pointcut cpc = new AnnotationMatchingPointcut(MultipleDataSourceLookup.class, true);
        Pointcut mpc = AnnotationMatchingPointcut.forMethodAnnotation(MultipleDataSourceLookup.class);

        ComposablePointcut pointcut = new ComposablePointcut(cpc).union(mpc);

        Map<String, String> includePatternsMap = getIncludePatterns(dynamicDataSourceProperties);
        if (includePatternsMap != null && includePatternsMap.size() > 0) {
            JdkRegexpMethodPointcut rpc = new JdkRegexpMethodPointcut();
            rpc.setPatterns(parseIncludePatterns(includePatternsMap));
            pointcut.union((Pointcut) rpc);
        }

        DynamicDataSourceAnnotationInterceptor interceptor = new DynamicDataSourceAnnotationInterceptor(MultipleDataSourceConstants.DATA_SOURCE_MASTER_KEY, includePatternsMap);

        MultipleDataSourceAnnotationAdvisor advisor = new MultipleDataSourceAnnotationAdvisor(pointcut, interceptor);
        advisor.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return advisor;
    }

    private Map<String, String> getIncludePatterns(MapMultipleDataSourceProperties dynamicDataSourceProperties) {
        if (dynamicDataSourceProperties == null) {
            return Collections.EMPTY_MAP;
        }
        Map<String, MultipleDataSourceProperties> multipleDataSource = dynamicDataSourceProperties.getMultipleDataSource();
        if (multipleDataSource == null) {
            return Collections.EMPTY_MAP;
        }
        Map<String, String> allIncludePatterns = new HashMap<>();
        multipleDataSource.forEach((key, datasourceProperties) -> {
            if (datasourceProperties.getIncludePatterns() != null && datasourceProperties.getIncludePatterns().size() > 0) {
                for (String includePattern : datasourceProperties.getIncludePatterns()) {
                    allIncludePatterns.put(includePattern, key);
                }
            }
        });
        return allIncludePatterns;
    }

    private String[] parseIncludePatterns(Map<String, String> includePatternsMap) {
        List<String> allIncludePatterns = new ArrayList<>();
        includePatternsMap.forEach((key, patterns) -> {
            allIncludePatterns.add(key);
        });
        return allIncludePatterns.isEmpty() ? null : allIncludePatterns.toArray(new String[allIncludePatterns.size()]);
    }

    @Primary
    @Bean("multipleDataSource")
    @ConditionalOnMissingBean(MultipleDataSource.class)
    public DataSource multipleDataSource(MapMultipleDataSourceProperties dynamicDataSourceProperties) {
        MultipleDataSource dynamicDataSource = new MultipleDataSource();

        int size = dynamicDataSourceProperties.getMultipleDataSource() == null ? 0 : dynamicDataSourceProperties.getMultipleDataSource().size();
        Map<Object, Object> targetDataSources = new HashMap<>(size + 1, 1.0F);

        createMultipleDatesSource(targetDataSources, dynamicDataSourceProperties.getMultipleDataSource());
        dynamicDataSource.setTargetDataSources(targetDataSources);

        DataSource masterDataSource = originDatasource;
        if (masterDataSource == null) {
            masterDataSource = (DataSource) targetDataSources.get(MultipleDataSourceConstants.DATA_SOURCE_MASTER_KEY);
        }

        if (masterDataSource != null) {
            targetDataSources.put(MultipleDataSourceConstants.DATA_SOURCE_MASTER_KEY, masterDataSource);
            dynamicDataSource.setDefaultTargetDataSource(masterDataSource);
        }

        return dynamicDataSource;
    }

    private void createMultipleDatesSource(Map<Object, Object> targetDataSources,
                                           Map<String, MultipleDataSourceProperties> multipleDataSourceProperties) {
        if (multipleDataSourceProperties == null) {
            return;
        }
        multipleDataSourceProperties.forEach((key, dataSourceProperties) -> {
            if (MultipleDataSourceConstants.DATA_SOURCE_MASTER_KEY.equals(key)) {
                // throw new RuntimeException("DataSource [spring.dynamic.datasource.slave.master] cannot appear.");
            }
            HikariDataSource dataSource = createDataSource(dataSourceProperties, HikariDataSource.class);
            if (dataSourceProperties.getName() == null || dataSourceProperties.getName().isEmpty()) {
                dataSource.setPoolName("MultipleDataSource-" + key);
            }else {
                dataSource.setPoolName("MultipleDataSource-" + dataSourceProperties.getName());
            }
            targetDataSources.put(key, dataSource);
        });
    }

    private <T> T createDataSource(DataSourceProperties properties, Class<? extends DataSource> type) {
        if (properties == null) {
            return null;
        }
        return (T) properties.initializeDataSourceBuilder().type(type).build();
    }
}
