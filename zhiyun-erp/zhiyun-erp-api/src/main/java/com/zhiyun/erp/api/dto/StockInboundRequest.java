package com.zhiyun.erp.api.dto;

import lombok.Data;

import java.util.List;

/**
 * 入库请求：一张业务单据一次提交，库存服务在同一事务内更新库存并逐行写台账。
 */
@Data
public class StockInboundRequest {

    /** 业务类型：1 采购入库（后续可扩展调拨、盘盈等） */
    private Integer bizType;

    /** 业务单据号（采购入库单号），与行号一起构成幂等唯一键 */
    private String bizDocNo;

    /** 操作人，未接入登录时传单据操作人标识 */
    private String operator;

    /** 入库明细行 */
    private List<StockInboundLineDTO> lines;
}
