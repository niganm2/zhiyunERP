package com.zhiyun.erp.common.api;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 通用分页返回体，各业务服务复用。
 * 计数字段使用 int 而非 long：全局 Jackson 会把 Long/long 序列化成字符串，
 * 而前端分页组件需要数字类型的 total，故此处用 int（21 亿以内足够）。
 *
 * @param <T> 当前页数据类型
 */
@Data
public class PageResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 总记录数 */
    private int total;

    /** 当前页码，从 1 开始 */
    private int pageNo;

    /** 每页条数 */
    private int pageSize;

    /** 当前页数据 */
    private List<T> records;

    public static <T> PageResult<T> of(long total, long pageNo, long pageSize, List<T> records) {
        PageResult<T> result = new PageResult<>();
        result.setTotal(Math.toIntExact(total));
        result.setPageNo(Math.toIntExact(pageNo));
        result.setPageSize(Math.toIntExact(pageSize));
        result.setRecords(records);
        return result;
    }
}
