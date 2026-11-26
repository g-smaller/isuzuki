package com.isuzuki.jdbc.datasources.aop;

import com.isuzuki.jdbc.datasources.DataSourceClassResolver;
import com.isuzuki.jdbc.datasources.MultipleDataSourceContextHolder;
import com.isuzuki.jdbc.datasources.annotation.MultipleDataSourceLookup;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.util.ClassUtils;

import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @author : 
 * @date : 2023/9/15
 * @description :
 */
public class DynamicDataSourceAnnotationInterceptor implements MethodInterceptor {
    private Logger logger = LoggerFactory.getLogger(getClass());

    private final String defaultLookupKey;
    private final Map<String, List<Pattern>> lookupKeyToPattern;
    private final Map<String, String> cacheMap = new ConcurrentHashMap<>();

    public DynamicDataSourceAnnotationInterceptor(String lookupKey,
                                                  Map<String, String> patternToLookupKey) {
        this.defaultLookupKey = lookupKey;
        this.lookupKeyToPattern = initPattern(patternToLookupKey);
    }

    private Map<String, List<Pattern>> initPattern(Map<String, String> patternToLookupKey) {
        if (patternToLookupKey == null) {
            return Collections.emptyMap();
        }
        Map<String, List<Pattern>> _patternMap = new HashMap<>();
        for (Map.Entry<String, String> entry : patternToLookupKey.entrySet()) {
            _patternMap.computeIfAbsent(entry.getValue(), (key) -> new ArrayList<>()).add(Pattern.compile(entry.getKey()));
        }
        return _patternMap;
    }

    @Nullable
    @Override
    public Object invoke(@Nonnull MethodInvocation invocation) throws Throwable {
        try {
            String lookupKey = determineCurrentLookupKey(invocation);
            MultipleDataSourceContextHolder.push(lookupKey);
            logger.info("DynamicDataSource @DynamicLookup Push Deque: {} - Size: {}", lookupKey, MultipleDataSourceContextHolder.keySize());
            return invocation.proceed();
        } finally {
            String lookupKey = MultipleDataSourceContextHolder.poll();
            logger.info("DynamicDataSource @DynamicLookup Poll Deque: {} - Size: {}", lookupKey, MultipleDataSourceContextHolder.keySize());
        }
    }

    private String determineCurrentLookupKey(MethodInvocation invocation) throws Throwable {
        Method method = invocation.getMethod();
        String proxyPattern = ClassUtils.getQualifiedMethodName(method, method.getDeclaringClass());

        String lookupCache = cacheMap.get(proxyPattern);
        if (!isEmpty(lookupCache)) {
            return lookupCache;
        }

        LookupKey lookupKey = getLookupKeyByDynamicLookup(invocation, proxyPattern);
        if (!lookupKey.valid()) {
            lookupKey = getLookupKeyByPattern(invocation, proxyPattern);
        }
        if (!lookupKey.valid()) {
            String noProxyPattern = ClassUtils.getQualifiedMethodName(method, invocation.getClass());
            lookupKey = getLookupKeyByPattern(invocation, noProxyPattern);
        }

        if (lookupKey.valid()) {
            cacheMap.put(lookupKey.getPattern(), lookupKey.getKey());
            return lookupKey.getKey();
        }
        return defaultLookupKey;
    }

    public LookupKey getLookupKeyByDynamicLookup(MethodInvocation invocation,  String proxyPattern) throws IllegalAccessException {
        Method method = invocation.getMethod();
        MultipleDataSourceLookup lookup = method.isAnnotationPresent(MultipleDataSourceLookup.class) ? method.getAnnotation(MultipleDataSourceLookup.class) : AnnotationUtils.findAnnotation(DataSourceClassResolver.targetClass(invocation), MultipleDataSourceLookup.class);
        if (lookup != null) {
            return LookupKey.of(proxyPattern, lookup.value());
        }
        return LookupKey.DEFAULT;
    }

    public LookupKey getLookupKeyByPattern(MethodInvocation invocation, String methodPattern) {
        LookupKey lookupKey = null;
        if (lookupKeyToPattern != null && lookupKeyToPattern.size() > 0) {
            boolean over = false;
            for (Map.Entry<String, List<Pattern>> entry : lookupKeyToPattern.entrySet()) {
                List<Pattern> patterns = entry.getValue();
                for (Pattern pattern : patterns) {
                    Matcher matcher1 = pattern.matcher(methodPattern);
                    if (matcher1.matches()) {
                        lookupKey = LookupKey.of(methodPattern, entry.getKey());
                        over = true;
                        break;
                    }
                }
                if (over) {
                    break;
                }
            }
        }
        return lookupKey == null ? LookupKey.DEFAULT : lookupKey;
    }

    private boolean isEmpty(String str) {
        return str == null || str.isEmpty() || str.length() == 0;
    }

    public static class LookupKey {
        public static final LookupKey DEFAULT = new LookupKey("", "");
        private String pattern;
        private String key;

        public static LookupKey of(String pattern, String key) {
            return new LookupKey(pattern, key);
        }

        public LookupKey(String pattern, String key) {
            this.pattern = pattern;
            this.key = key;
        }

        public String getPattern() {
            return pattern;
        }

        public String getKey() {
            return key;
        }

        public boolean valid() {
            return pattern != null && pattern.length() > 0 && key != null && key.length() > 0;
        }
    }
}
