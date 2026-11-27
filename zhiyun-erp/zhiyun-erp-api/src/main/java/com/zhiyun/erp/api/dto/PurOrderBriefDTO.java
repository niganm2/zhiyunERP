package com.zhiyun.erp.api.dto;

import lombok.Data;

/**
 * 采购订单简要信息，供跨服务调用在创建后回查订单号使用。
 * 交易服务的详情接口字段更多，Jackson 反序列化时会忽略未声明字段。
 */
@Data
public class PurOrderBriefDTO {

    /** 采购订单主键 */
    private Long id;

    /** 采购订单号，例如 PO202611090001 */
    private String orderNo;

    /** 订单状态：0 草稿 / 1 已审核 / 2 部分入库 / 3 已完成 / 4 已关闭 */
    private Integer status;
}
