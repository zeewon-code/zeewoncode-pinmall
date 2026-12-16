package com.zeewoncode.pinmall.utils;

import com.alibaba.fastjson.JSON;
import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.MappedJdbcTypes;
import org.apache.ibatis.type.MappedTypes;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/**
 * MyBatis 类型处理器：List&lt;String&gt; 与 JSON 字符串（VARCHAR 列）互转
 */
@MappedJdbcTypes(JdbcType.VARCHAR)
@MappedTypes(List.class)
public class StringListTypeHandler extends BaseTypeHandler<List<String>> {

    /**
     * 写入数据库前，将 List&lt;String&gt; 序列化为 JSON 字符串
     */
    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, List<String> parameter, JdbcType jdbcType)
            throws SQLException {
        // Java List -> JSON 字符串 -> 数据库
        ps.setString(i, JSON.toJSONString(parameter));
    }

    /**
     * 按列名读取 JSON 字符串并反序列化为 List&lt;String&gt;
     */
    @Override
    public List<String> getNullableResult(ResultSet rs, String columnName) throws SQLException {
        String json = rs.getString(columnName);
        return JSON.parseArray(json, String.class);
    }

    /**
     * 按列索引读取 JSON 字符串并反序列化为 List&lt;String&gt;
     */
    @Override
    public List<String> getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        String json = rs.getString(columnIndex);
        return JSON.parseArray(json, String.class);
    }

    /**
     * 从存储过程结果集按列索引读取 JSON 字符串并反序列化为 List&lt;String&gt;
     */
    @Override
    public List<String> getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        String json = cs.getString(columnIndex);
        return JSON.parseArray(json, String.class);
    }
}