package com.zeewoncode.pinmall.utils;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 集合收集工具类：提供空安全的 List 转 Map、字段提取并去重等常用操作
 */
public class SafeCollectors {

    /**
     * 工具类禁止实例化
     */
    private SafeCollectors() { throw new UnsupportedOperationException(); }

    //安全的 List 转 Map
    public static <E, K> Map<K, E> toMap(List<E> list, Function<E, K> keyFn) {
        if (list == null || list.isEmpty()) return Collections.emptyMap();
        return list.stream().collect(Collectors.toMap(keyFn, Function.identity(), (a, b) -> a));
    }

    //安全的字段提取 + 去重
    public static <E, V> List<V> distinctValues(Collection<E> src, Function<E, V> fn) {
        if (src == null || src.isEmpty()) return Collections.emptyList();
        return src.stream().map(fn).filter(Objects::nonNull).distinct().collect(Collectors.toList());
    }
}
