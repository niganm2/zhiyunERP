package com.zhiyun.erp.api.client;

import com.zhiyun.erp.api.dto.MaterialAvailabilityDTO;
import com.zhiyun.erp.api.dto.MaterialCostDTO;
import com.zhiyun.erp.api.dto.StockInboundRequest;
import com.zhiyun.erp.api.dto.StockOutboundCostDTO;
import com.zhiyun.erp.api.dto.StockOutboundRequest;
import com.zhiyun.erp.api.dto.StockReleaseRequest;
import com.zhiyun.erp.api.dto.StockReserveRequest;
import com.zhiyun.erp.common.api.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 库存服务（erp-inventory）的跨服务调用契约。
 * 库存是唯一写入口：交易服务审核入库单后通过本接口加库存，禁止直接改 inv_ 表。
 */
@FeignClient(name = "erp-inventory", contextId = "inventoryClient")
public interface InventoryClient {

    /**
     * 入库过账：同一单据同一业务类型只会成功一次（台账唯一键做幂等兜底）。
     */
    @PostMapping("/api/inventory/stock/inbound")
    Result<Void> inbound(@RequestBody StockInboundRequest request);

    /**
     * 出库过账：校验可用量后扣减库存并写台账，返回每行出库成本。
     * 任一行库存不足整单失败；同一单据同一业务类型只会成功一次。
     */
    @PostMapping("/api/inventory/stock/outbound")
    Result<List<StockOutboundCostDTO>> outbound(@RequestBody StockOutboundRequest request);

    /**
     * 库存预占：校验仓库级可用量后累加锁定并写预占记录。
     * 同一单据同一业务类型只会成功一次。
     */
    @PostMapping("/api/inventory/stock/reserve")
    Result<Void> reserve(@RequestBody StockReserveRequest request);

    /**
     * 预占释放：按单据整单释放剩余锁定量（销售订单关闭时调用）。
     */
    @PostMapping("/api/inventory/stock/release")
    Result<Void> release(@RequestBody StockReleaseRequest request);

    /**
     * 查询指定仓库下若干物料的移动加权平均单价（生产完工按领料成本估算单位成本）。
     * materialIds 用英文逗号分隔，避免 Feign 集合参数编码差异。
     */
    @GetMapping("/api/inventory/stock/avg-cost")
    Result<List<MaterialCostDTO>> listAvgCosts(@RequestParam("warehouseId") Long warehouseId,
                                               @RequestParam("materialIds") String materialIds);

    /**
     * 查询若干物料的跨仓库可用量（现有量、锁库量、可用量），供 MRP 做净需求扣减。
     * materialIds 用英文逗号分隔，避免 Feign 集合参数编码差异。
     */
    @GetMapping("/api/inventory/stock/availability")
    Result<List<MaterialAvailabilityDTO>> listAvailability(@RequestParam("materialIds") String materialIds);
}
