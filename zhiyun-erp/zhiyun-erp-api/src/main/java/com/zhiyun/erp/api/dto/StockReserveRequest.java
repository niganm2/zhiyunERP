package com.zhiyun.erp.api.dto;

import lombok.Data;

import java.util.List;

/**
 * 库存预占请求：一张业务单据一次提交，库存服务在同一事务内校验仓库级可用量、
 * 累加锁定量并逐行写预占记录。任一行可用量不足则整单失败回滚。
 */
@Data
public class StockReserveRequest {

    /** 业务类型：1 销售订单预占（后续可扩展生产领料预占等） */
    private Integer bizType;

    /** 业务单据号（销售订单号），与行号一起构成预占唯一键 */
    private String bizDocNo;

    /** 预占仓库 ID：销售订单审核时选定发货仓库 */
    private Long warehouseId;

    /** 预占明细行 */
    private List<StockReserveLineDTO> lines;
}
