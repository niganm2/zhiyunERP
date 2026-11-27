package com.zhiyun.erp.api.dto;

import lombok.Data;

/**
 * 物料精简信息，供其他服务（采购/销售/生产/库存）通过 Feign 获取。
 * 只保留跨服务真正需要的字段，避免把整张物料表暴露出去。
 */
@Data
public class MaterialOptionDTO {

    /** 物料主键（雪花 ID，序列化为字符串） */
    private Long id;

    /** 物料编码 */
    private String materialCode;

    /** 物料名称 */
    private String materialName;

    /** 规格型号 */
    private String spec;

    /** 计量单位名称 */
    private String unitName;
}
