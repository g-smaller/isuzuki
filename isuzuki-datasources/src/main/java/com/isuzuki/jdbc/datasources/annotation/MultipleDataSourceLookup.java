package com.isuzuki.jdbc.datasources.annotation;


import com.isuzuki.jdbc.datasources.MultipleDataSourceConstants;

import java.lang.annotation.*;

/**
 * @author : 
 * @date : 2023/9/15
 * @description :
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
public @interface MultipleDataSourceLookup {

    String value() default MultipleDataSourceConstants.DATA_SOURCE_MASTER_KEY;

}
