package com.zhiyun.erp.production.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.api.client.InventoryClient;
import com.zhiyun.erp.api.client.TradeClient;
import com.zhiyun.erp.api.dto.BomLineOptionDTO;
import com.zhiyun.erp.api.dto.BomOptionDTO;
import com.zhiyun.erp.api.dto.MaterialAvailabilityDTO;
import com.zhiyun.erp.api.dto.MaterialOptionDTO;
import com.zhiyun.erp.api.dto.PurOrderBriefDTO;
import com.zhiyun.erp.api.dto.PurOrderCreateDTO;
import com.zhiyun.erp.api.dto.PurOrderCreateLineDTO;
import com.zhiyun.erp.api.dto.SalesDemandDTO;
import com.zhiyun.erp.api.dto.SupplierPriceDefaultDTO;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.production.dto.MrpBatchPurchaseDTO;
import com.zhiyun.erp.production.dto.MrpBatchPurchaseLineDTO;
import com.zhiyun.erp.production.dto.MrpBatchWorkOrderDTO;
import com.zhiyun.erp.production.dto.MrpConvertDTO;
import com.zhiyun.erp.production.dto.MrpRunDTO;
import com.zhiyun.erp.production.dto.MrpRunQuery;
import com.zhiyun.erp.production.dto.MrpSupplierBatchPurchaseDTO;
import com.zhiyun.erp.production.dto.MrpToWorkOrderDTO;
import com.zhiyun.erp.production.dto.WorkOrderLineSaveDTO;
import com.zhiyun.erp.production.dto.WorkOrderSaveDTO;
import com.zhiyun.erp.production.entity.PrdMrpRun;
import com.zhiyun.erp.production.entity.PrdMrpSuggestion;
import com.zhiyun.erp.production.mapper.PrdMrpRunMapper;
import com.zhiyun.erp.production.mapper.PrdMrpSuggestionMapper;
import com.zhiyun.erp.production.vo.MrpBatchItemVO;
import com.zhiyun.erp.production.vo.MrpBatchResultVO;
import com.zhiyun.erp.production.vo.MrpResultVO;
import com.zhiyun.erp.production.vo.MrpRunVO;
import com.zhiyun.erp.production.vo.MrpSuggestionVO;
import com.zhiyun.erp.production.vo.MrpSupplierBatchResultVO;
import com.zhiyun.erp.production.vo.MrpSupplierGroupVO;
import com.zhiyun.erp.production.vo.MrpToWorkOrderVO;
import com.zhiyun.erp.production.vo.WorkOrderVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * MRP 运算服务：销售需求 → 按 BOM 逐层展开 → 扣减可用库存 → 生成采购 / 生产建议。
 *
 * 运算口径：
 * 1. 独立需求来自已审核 / 部分出库销售订单的未发货数量；
 * 2. 某个物料有启用 BOM 时生成生产建议，并把净需求按「单位用量 × (1 + 损耗率)」展开为子件毛需求；
 *    没有 BOM 时生成采购建议；
 * 3. 库存可用量按物料跨仓库汇总，逐笔需求依次扣减，扣完为止；
 * 4. 运算结果落表（批次 + 建议明细），支持历史查询；建议转单后回写转单标记，防止重复转单。
 */
@Service
@RequiredArgsConstructor
public class MrpService {

    /** 建议类型：采购 */
    private static final int TYPE_PURCHASE = 1;

    /** 建议类型：生产 */
    private static final int TYPE_PRODUCE = 2;

    /** 转单状态：未转单 */
    private static final int CONVERT_NO = 0;

    /** 转单状态：已转单 */
    private static final int CONVERT_YES = 1;

    /** BOM 最大展开层级，防止异常数据导致递归过深 */
    private static final int MAX_LEVEL = 10;

    /** 当前阶段未接入登录，创建人固定为 0 */
    private static final Long CURRENT_USER_ID = 0L;

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final TradeClient tradeClient;
    private final PlatformDataCacheService platformDataCache;
    private final InventoryClient inventoryClient;
    private final PrdWorkOrderService prdWorkOrderService;
    private final PrdMrpRunMapper prdMrpRunMapper;
    private final PrdMrpSuggestionMapper prdMrpSuggestionMapper;
    private final DocNoService docNoService;
    private final TransactionTemplate transactionTemplate;

    /**
     * 执行 MRP 运算，并把本次运算的批次与建议明细落表。
     * 运算无需求时也会生成一条空批次，便于历史追溯。
     */
    @Transactional(rollbackFor = Exception.class)
    public MrpResultVO run(MrpRunDTO dto) {
        boolean useStock = !Boolean.FALSE.equals(dto.getUseStock());
        boolean useReserved = !Boolean.FALSE.equals(dto.getUseReserved());

        // 1. 拉取独立需求（销售订单未发货行）
        List<SalesDemandDTO> rawDemands = data(tradeClient.listSalesDemand(
                dto.getDateTo() == null ? null : dto.getDateTo().toString()));
        List<SalesDemandDTO> demands = rawDemands.stream()
                .filter(d -> d.getMaterialId() != null && d.getRemainQty() != null
                        && d.getRemainQty().compareTo(ZERO) > 0)
                .toList();

        MrpResultVO result = new MrpResultVO();
        result.setPlanDate(dto.getPlanDate());
        result.setDemandCount(demands.size());
        result.setDemandOrderCount((int) demands.stream()
                .map(SalesDemandDTO::getOrderNo)
                .filter(StringUtils::hasText)
                .distinct()
                .count());
        if (demands.isEmpty()) {
            result.setSuggestionCount(0);
            result.setPurchaseCount(0);
            result.setProduceCount(0);
            result.setSuggestions(List.of());
            persistRun(dto, useStock, useReserved, result);
            return result;
        }

        // 2. 一次性拉取 BOM、物料、库存可用量，后续全部在内存计算，避免逐层远程调用
        //    BOM / 物料 / 供应商价格走 60s 本地缓存，避免每次运算重复拉取低频主数据
        Map<Long, BomOptionDTO> bomMap = platformDataCache.bomOptions().stream()
                .collect(Collectors.toMap(BomOptionDTO::getMaterialId, Function.identity(), (a, b) -> a));
        Map<Long, MaterialOptionDTO> materialMap = platformDataCache.materialOptions().stream()
                .collect(Collectors.toMap(MaterialOptionDTO::getId, Function.identity(), (a, b) -> a));
        // 物料默认供应商价格：采购建议据此回填建议供应商、单价与税率，供按供应商分组转单
        Map<Long, SupplierPriceDefaultDTO> supplierPriceMap = platformDataCache.supplierPriceDefaults(
                        dto.getPlanDate() == null ? null : dto.getPlanDate().toString())
                .stream()
                .collect(Collectors.toMap(SupplierPriceDefaultDTO::getMaterialId, Function.identity(), (a, b) -> a));

        Set<Long> materialIds = new LinkedHashSet<>();
        demands.forEach(d -> materialIds.add(d.getMaterialId()));
        bomMap.values().forEach(bom -> {
            materialIds.add(bom.getMaterialId());
            if (bom.getLines() != null) {
                bom.getLines().forEach(line -> {
                    if (line.getMaterialId() != null) {
                        materialIds.add(line.getMaterialId());
                    }
                });
            }
        });

        Map<Long, MaterialAvailabilityDTO> availabilityMap =
                data(inventoryClient.listAvailability(joinIds(materialIds))).stream()
                        .collect(Collectors.toMap(MaterialAvailabilityDTO::getMaterialId, Function.identity(), (a, b) -> a));

        // 剩余可用量：逐笔需求扣减；不考虑库存时全部为 0，相当于不冲抵
        Map<Long, BigDecimal> remainAvailMap = new HashMap<>();
        if (useStock) {
            for (MaterialAvailabilityDTO availability : availabilityMap.values()) {
                BigDecimal avail = useReserved ? availability.getAvailableQty() : availability.getQtyOnHand();
                if (avail == null || avail.compareTo(ZERO) < 0) {
                    avail = ZERO;
                }
                remainAvailMap.put(availability.getMaterialId(), avail);
            }
        }

        // 3. 广度优先逐层展开；同一物料的多笔需求会累加毛需求、依次扣减库存
        Map<Long, SuggestionAgg> aggMap = new LinkedHashMap<>();
        Deque<DemandNode> queue = new ArrayDeque<>();
        for (SalesDemandDTO demand : demands) {
            Set<Long> path = new HashSet<>();
            path.add(demand.getMaterialId());
            queue.add(new DemandNode(demand.getMaterialId(), demand.getRemainQty(), 0,
                    StringUtils.hasText(demand.getOrderNo()) ? demand.getOrderNo() : "销售需求", path));
        }

        while (!queue.isEmpty()) {
            DemandNode node = queue.poll();
            SuggestionAgg agg = aggMap.computeIfAbsent(node.materialId(), id -> new SuggestionAgg());
            agg.demandQty = agg.demandQty.add(node.qty());
            agg.level = Math.min(agg.level, node.level());
            agg.sources.add(node.source());

            // 扣减可用库存，得到本次净需求
            BigDecimal remainAvail = useStock
                    ? remainAvailMap.getOrDefault(node.materialId(), ZERO)
                    : ZERO;
            BigDecimal netQty = node.qty();
            if (remainAvail.compareTo(ZERO) > 0) {
                BigDecimal consume = remainAvail.min(node.qty());
                remainAvailMap.put(node.materialId(), remainAvail.subtract(consume));
                netQty = node.qty().subtract(consume);
            }
            if (netQty.compareTo(ZERO) <= 0) {
                continue;
            }

            agg.suggestQty = agg.suggestQty.add(netQty);
            BomOptionDTO bom = bomMap.get(node.materialId());
            if (bom == null || bom.getLines() == null || bom.getLines().isEmpty()) {
                agg.suggestType = TYPE_PURCHASE;
                continue;
            }

            agg.suggestType = TYPE_PRODUCE;
            agg.bomCode = bom.getBomCode();
            if (node.level() >= MAX_LEVEL) {
                continue;
            }

            String childSource = "由 " + materialName(materialMap, node.materialId()) + " 展开";
            for (BomLineOptionDTO line : bom.getLines()) {
                // 环形 BOM 保护：当前展开路径上已出现过的物料不再继续展开
                if (line.getMaterialId() == null || line.getQtyPer() == null
                        || node.path().contains(line.getMaterialId())) {
                    continue;
                }
                BigDecimal lossRate = line.getLossRate() == null ? ZERO : line.getLossRate();
                BigDecimal childQty = netQty.multiply(line.getQtyPer())
                        .multiply(BigDecimal.ONE.add(lossRate))
                        .setScale(4, RoundingMode.HALF_UP);
                if (childQty.compareTo(ZERO) <= 0) {
                    continue;
                }
                Set<Long> childPath = new HashSet<>(node.path());
                childPath.add(line.getMaterialId());
                queue.add(new DemandNode(line.getMaterialId(), childQty, node.level() + 1, childSource, childPath));
            }
        }

        // 4. 组装建议：只为净需求 > 0 的物料生成建议
        List<MrpSuggestionVO> suggestions = new ArrayList<>();
        for (Map.Entry<Long, SuggestionAgg> entry : aggMap.entrySet()) {
            SuggestionAgg agg = entry.getValue();
            if (agg.suggestType == null || agg.suggestQty.compareTo(ZERO) <= 0) {
                continue;
            }
            MrpSuggestionVO vo = new MrpSuggestionVO();
            vo.setLevel(agg.level);
            vo.setMaterialId(entry.getKey());
            MaterialOptionDTO material = materialMap.get(entry.getKey());
            if (material != null) {
                vo.setMaterialCode(material.getMaterialCode());
                vo.setMaterialName(material.getMaterialName());
                vo.setSpec(material.getSpec());
                vo.setUnitName(material.getUnitName());
            }
            MaterialAvailabilityDTO availability = availabilityMap.get(entry.getKey());
            vo.setStockQty(availability == null || availability.getQtyOnHand() == null
                    ? ZERO : availability.getQtyOnHand());
            vo.setReservedQty(availability == null || availability.getQtyLocked() == null
                    ? ZERO : availability.getQtyLocked());
            vo.setAvailableQty(availability == null || availability.getAvailableQty() == null
                    ? ZERO : availability.getAvailableQty());
            vo.setDemandQty(agg.demandQty.setScale(4, RoundingMode.HALF_UP));
            vo.setSuggestQty(agg.suggestQty.setScale(4, RoundingMode.HALF_UP));
            vo.setSuggestType(agg.suggestType);
            vo.setBomCode(agg.bomCode);
            vo.setSource(String.join(",", agg.sources));

            // 建议供应商与价格：仅采购建议回填，未匹配到供应商价格时保持 0 / 空
            vo.setSupplierId(0L);
            vo.setSupplierName("");
            vo.setSuggestPrice(ZERO);
            vo.setTaxRate(ZERO);
            if (agg.suggestType == TYPE_PURCHASE) {
                SupplierPriceDefaultDTO supplierPrice = supplierPriceMap.get(entry.getKey());
                if (supplierPrice != null) {
                    vo.setSupplierId(supplierPrice.getSupplierId());
                    vo.setSupplierName(supplierPrice.getSupplierName() == null
                            ? "" : supplierPrice.getSupplierName());
                    vo.setSuggestPrice(supplierPrice.getPrice() == null ? ZERO : supplierPrice.getPrice());
                    vo.setTaxRate(supplierPrice.getTaxRate() == null ? ZERO : supplierPrice.getTaxRate());
                }
            }
            suggestions.add(vo);
        }

        suggestions.sort(Comparator.comparingInt(MrpSuggestionVO::getLevel)
                .thenComparing(vo -> vo.getMaterialCode() == null ? "" : vo.getMaterialCode()));

        result.setSuggestionCount(suggestions.size());
        result.setProduceCount((int) suggestions.stream()
                .filter(vo -> vo.getSuggestType() == TYPE_PRODUCE).count());
        result.setPurchaseCount((int) suggestions.stream()
                .filter(vo -> vo.getSuggestType() == TYPE_PURCHASE).count());
        result.setSuggestions(suggestions);

        // 落表：批次 + 建议明细，并回填批次主键与建议行主键
        persistRun(dto, useStock, useReserved, result);
        return result;
    }

    /**
     * 生产建议一键转生产工单草稿。
     * 只展开一层直接子件：工单用料 = 建议数量 × 单位用量 × (1 + 损耗率)。
     * 传入 suggestionId 时先认领建议行（条件更新防并发重复转单），转单成功后回写工单号。
     */
    @Transactional(rollbackFor = Exception.class)
    public MrpToWorkOrderVO toWorkOrder(MrpToWorkOrderDTO dto) {
        if (dto.getSuggestionId() != null) {
            claimSuggestion(dto.getSuggestionId(), TYPE_PRODUCE, dto.getMaterialId());
        }
        return createWorkOrder(dto.getMaterialId(), dto.getQty(), dto.getPlanStart(), dto.getPlanEnd(),
                dto.getRemark(), dto.getSuggestionId());
    }

    /**
     * 生产建议批量转生产工单：每条建议生成一张独立工单，数量取建议数量。
     * 每条建议使用独立事务，单条失败只记录失败原因，不影响整批其他建议。
     */
    public MrpBatchResultVO batchToWorkOrder(MrpBatchWorkOrderDTO dto) {
        LocalDate planStart = dto.getPlanStart() == null ? LocalDate.now() : dto.getPlanStart();
        LocalDate planEnd = dto.getPlanEnd() == null ? planStart.plusDays(7) : dto.getPlanEnd();
        if (planEnd.isBefore(planStart)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "计划完工日期不能早于计划开工日期");
        }
        String remark = StringUtils.hasText(dto.getRemark()) ? dto.getRemark() : "MRP 批量转单生成";

        List<MrpBatchItemVO> items = new ArrayList<>();
        for (Long suggestionId : dto.getSuggestionIds().stream().distinct().toList()) {
            MrpBatchItemVO item = new MrpBatchItemVO();
            item.setSuggestionId(suggestionId);
            try {
                // 独立事务：认领建议 + 建工单 + 回写工单号，任一步失败只回滚当前这条
                MrpToWorkOrderVO created = transactionTemplate.execute(status -> {
                    PrdMrpSuggestion suggestion = prdMrpSuggestionMapper.selectById(suggestionId);
                    if (suggestion == null) {
                        throw new BusinessException(ResultCode.NOT_FOUND, "MRP 建议不存在");
                    }
                    item.setMaterialCode(suggestion.getMaterialCode());
                    item.setMaterialName(suggestion.getMaterialName());
                    claimSuggestion(suggestionId, TYPE_PRODUCE, null);
                    return createWorkOrder(suggestion.getMaterialId(), suggestion.getSuggestQty(),
                            planStart, planEnd, remark, suggestionId);
                });
                item.setSuccess(true);
                item.setDocNo(created == null ? null : created.getWoNo());
            } catch (BusinessException e) {
                item.setSuccess(false);
                item.setMessage(e.getMessage());
            } catch (Exception e) {
                item.setSuccess(false);
                item.setMessage("转单失败：" + e.getMessage());
            }
            items.add(item);
        }
        return buildBatchResult(items);
    }

    /**
     * 采购建议批量转采购订单：多条采购建议合并为一张采购订单（多明细行）。
     * 先逐条条件更新认领建议，任一条已被转单则整批失败；交易服务建单成功后把订单号回写所有建议行。
     * 整批在同一个本地事务内，采购订单创建失败会回滚已认领的转单标记。
     */
    @Transactional(rollbackFor = Exception.class)
    public MrpBatchResultVO batchToPurchaseOrder(MrpBatchPurchaseDTO dto) {
        List<MrpBatchPurchaseLineDTO> lines = dto.getLines();
        List<MrpBatchItemVO> items = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            MrpBatchPurchaseLineDTO line = lines.get(i);
            PrdMrpSuggestion suggestion = prdMrpSuggestionMapper.selectById(line.getSuggestionId());
            if (suggestion == null) {
                throw new BusinessException(ResultCode.NOT_FOUND, "第 " + (i + 1) + " 行 MRP 建议不存在");
            }
            if (suggestion.getSuggestType() != TYPE_PURCHASE) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "第 " + (i + 1) + " 行不是采购建议");
            }
            if (!line.getMaterialId().equals(suggestion.getMaterialId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "第 " + (i + 1) + " 行物料与 MRP 建议不一致");
            }
            claimSuggestion(line.getSuggestionId(), TYPE_PURCHASE, line.getMaterialId());

            MrpBatchItemVO item = new MrpBatchItemVO();
            item.setSuggestionId(line.getSuggestionId());
            item.setMaterialCode(suggestion.getMaterialCode());
            item.setMaterialName(suggestion.getMaterialName());
            items.add(item);
        }

        List<PurOrderCreateLineDTO> createLines = lines.stream().map(line -> {
            PurOrderCreateLineDTO createLine = new PurOrderCreateLineDTO();
            createLine.setMaterialId(line.getMaterialId());
            createLine.setQty(line.getQty());
            createLine.setPrice(line.getPrice());
            createLine.setTaxRate(line.getTaxRate());
            return createLine;
        }).toList();
        String orderNo = createPurOrder(dto.getSupplierId(), dto.getOrderDate(), dto.getExpectDate(),
                StringUtils.hasText(dto.getRemark()) ? dto.getRemark() : "MRP 批量转单生成", createLines);

        for (MrpBatchItemVO item : items) {
            completeConvert(item.getSuggestionId(), orderNo);
            item.setSuccess(true);
            item.setDocNo(orderNo);
        }
        MrpBatchResultVO result = buildBatchResult(items);
        result.setDocNo(orderNo);
        return result;
    }

    /**
     * 采购建议按供应商分组批量转采购订单：同一供应商的建议合并为一张采购订单。
     * 供应商、单价、税率取 MRP 运算时回填的建议值；每个供应商独立事务，允许部分供应商成功。
     * 未匹配到默认供应商的建议单独成组并标记失败，不影响其他供应商建单。
     */
    public MrpSupplierBatchResultVO batchToPurchaseOrderBySupplier(MrpSupplierBatchPurchaseDTO dto) {
        String remark = StringUtils.hasText(dto.getRemark()) ? dto.getRemark() : "MRP 按供应商分组转单生成";

        // 1. 先整体校验，任一建议不存在或不是采购建议则直接拒绝，避免部分分组被悄悄跳过
        List<PrdMrpSuggestion> suggestions = new ArrayList<>();
        for (Long suggestionId : dto.getSuggestionIds().stream().distinct().toList()) {
            PrdMrpSuggestion suggestion = prdMrpSuggestionMapper.selectById(suggestionId);
            if (suggestion == null) {
                throw new BusinessException(ResultCode.NOT_FOUND, "MRP 建议不存在：" + suggestionId);
            }
            if (suggestion.getSuggestType() != TYPE_PURCHASE) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "仅采购建议支持按供应商分组转单：" + suggestion.getMaterialCode());
            }
            suggestions.add(suggestion);
        }

        // 2. 按供应商分组；supplier_id = 0 表示未匹配默认供应商
        Map<Long, List<PrdMrpSuggestion>> groupMap = new LinkedHashMap<>();
        for (PrdMrpSuggestion suggestion : suggestions) {
            Long supplierId = suggestion.getSupplierId() == null ? 0L : suggestion.getSupplierId();
            groupMap.computeIfAbsent(supplierId, key -> new ArrayList<>()).add(suggestion);
        }

        // 3. 每个供应商独立事务建单
        List<MrpSupplierGroupVO> groups = new ArrayList<>();
        int successCount = 0;
        for (Map.Entry<Long, List<PrdMrpSuggestion>> entry : groupMap.entrySet()) {
            Long supplierId = entry.getKey();
            List<PrdMrpSuggestion> groupSuggestions = entry.getValue();
            MrpSupplierGroupVO group = new MrpSupplierGroupVO();
            group.setSupplierId(supplierId);
            group.setSupplierName(groupSuggestions.get(0).getSupplierName());
            List<MrpBatchItemVO> items = groupSuggestions.stream()
                    .map(this::toBatchItem)
                    .toList();
            group.setItems(items);

            if (supplierId == 0L) {
                markGroupFailed(group, items, "未匹配默认供应商，请先在供应商价格中维护该物料的供应商与价格");
                groups.add(group);
                continue;
            }

            try {
                List<PurOrderCreateLineDTO> lines = groupSuggestions.stream().map(suggestion -> {
                    PurOrderCreateLineDTO line = new PurOrderCreateLineDTO();
                    line.setMaterialId(suggestion.getMaterialId());
                    line.setQty(suggestion.getSuggestQty());
                    line.setPrice(suggestion.getSuggestPrice() == null ? ZERO : suggestion.getSuggestPrice());
                    line.setTaxRate(suggestion.getTaxRate() == null ? ZERO : suggestion.getTaxRate());
                    return line;
                }).toList();

                // 独立事务：认领本组建议 + 建单 + 回写订单号，失败只回滚本组
                String orderNo = transactionTemplate.execute(status -> {
                    groupSuggestions.forEach(suggestion ->
                            claimSuggestion(suggestion.getId(), TYPE_PURCHASE, suggestion.getMaterialId()));
                    String created = createPurOrder(supplierId, dto.getOrderDate(), dto.getExpectDate(),
                            remark, lines);
                    groupSuggestions.forEach(suggestion -> completeConvert(suggestion.getId(), created));
                    return created;
                });
                group.setSuccess(true);
                group.setDocNo(orderNo);
                group.setMessage("已生成采购订单 " + orderNo);
                items.forEach(item -> {
                    item.setSuccess(true);
                    item.setDocNo(orderNo);
                });
                successCount += items.size();
            } catch (BusinessException e) {
                markGroupFailed(group, items, e.getMessage());
            } catch (Exception e) {
                markGroupFailed(group, items, "转单失败：" + e.getMessage());
            }
            groups.add(group);
        }

        MrpSupplierBatchResultVO result = new MrpSupplierBatchResultVO();
        result.setGroupCount(groups.size());
        result.setSuccessGroupCount((int) groups.stream()
                .filter(group -> Boolean.TRUE.equals(group.getSuccess())).count());
        result.setFailGroupCount(groups.size() - result.getSuccessGroupCount());
        result.setSuccessCount(successCount);
        result.setFailCount(suggestions.size() - successCount);
        result.setGroups(groups);
        return result;
    }

    /**
     * 跨服务创建采购订单并回查订单号；创建或回查失败统一抛业务异常。
     */
    private String createPurOrder(Long supplierId, LocalDate orderDate, LocalDate expectDate,
                                  String remark, List<PurOrderCreateLineDTO> lines) {
        PurOrderCreateDTO createDTO = new PurOrderCreateDTO();
        createDTO.setSupplierId(supplierId);
        createDTO.setOrderDate(orderDate.toString());
        createDTO.setExpectDate(expectDate == null ? null : expectDate.toString());
        createDTO.setRemark(remark);
        createDTO.setLines(lines);

        Result<Long> createResult = tradeClient.createPurOrder(createDTO);
        if (createResult == null || createResult.getCode() != 200 || createResult.getData() == null) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "采购订单创建失败：" + (createResult == null ? "交易服务无响应" : createResult.getMessage()));
        }

        Result<PurOrderBriefDTO> detailResult = tradeClient.getPurOrder(createResult.getData());
        if (detailResult == null || detailResult.getCode() != 200 || detailResult.getData() == null
                || !StringUtils.hasText(detailResult.getData().getOrderNo())) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "采购订单已创建，但查询订单号失败，请到采购订单核对");
        }
        return detailResult.getData().getOrderNo();
    }

    /** 供分组结果使用的建议行精简信息 */
    private MrpBatchItemVO toBatchItem(PrdMrpSuggestion suggestion) {
        MrpBatchItemVO item = new MrpBatchItemVO();
        item.setSuggestionId(suggestion.getId());
        item.setMaterialCode(suggestion.getMaterialCode());
        item.setMaterialName(suggestion.getMaterialName());
        return item;
    }

    /** 标记整个供应商分组失败，并把失败原因同步到组内每条建议 */
    private void markGroupFailed(MrpSupplierGroupVO group, List<MrpBatchItemVO> items, String message) {
        group.setSuccess(false);
        group.setMessage(message);
        items.forEach(item -> {
            item.setSuccess(false);
            item.setMessage(message);
        });
    }

    /**
     * 按产出物料与数量创建工单草稿，供单条转单与批量转单共用。
     * 建议行的认领由调用方在事务内完成；传入 suggestionId 时创建成功后回写工单号。
     */
    private MrpToWorkOrderVO createWorkOrder(Long materialId, BigDecimal qty, LocalDate planStart,
                                             LocalDate planEnd, String remark, Long suggestionId) {
        BomOptionDTO bom = platformDataCache.bomOptions().stream()
                .filter(option -> option.getMaterialId().equals(materialId))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ResultCode.BAD_REQUEST,
                        "该物料未配置启用 BOM，无法生成生产工单"));

        LocalDate start = planStart == null ? LocalDate.now() : planStart;
        LocalDate end = planEnd == null ? start.plusDays(7) : planEnd;
        if (end.isBefore(start)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "计划完工日期不能早于计划开工日期");
        }

        List<WorkOrderLineSaveDTO> lines = new ArrayList<>();
        for (BomLineOptionDTO line : bom.getLines()) {
            BigDecimal lossRate = line.getLossRate() == null ? ZERO : line.getLossRate();
            BigDecimal requireQty = qty.multiply(line.getQtyPer())
                    .multiply(BigDecimal.ONE.add(lossRate))
                    .setScale(4, RoundingMode.HALF_UP);
            if (requireQty.compareTo(ZERO) <= 0) {
                continue;
            }
            WorkOrderLineSaveDTO lineDTO = new WorkOrderLineSaveDTO();
            lineDTO.setMaterialId(line.getMaterialId());
            lineDTO.setRequireQty(requireQty);
            lines.add(lineDTO);
        }
        if (lines.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该 BOM 没有有效子件，无法生成生产工单");
        }

        WorkOrderSaveDTO saveDTO = new WorkOrderSaveDTO();
        saveDTO.setMaterialId(materialId);
        saveDTO.setPlanQty(qty);
        saveDTO.setPlanStart(start);
        saveDTO.setPlanEnd(end);
        saveDTO.setRemark(StringUtils.hasText(remark) ? remark : "MRP 运算生成");
        saveDTO.setLines(lines);

        Long workOrderId = prdWorkOrderService.save(saveDTO);
        WorkOrderVO detail = prdWorkOrderService.getDetail(workOrderId);

        if (suggestionId != null) {
            completeConvert(suggestionId, detail.getWoNo());
        }

        MrpToWorkOrderVO vo = new MrpToWorkOrderVO();
        vo.setWorkOrderId(workOrderId);
        vo.setWoNo(detail.getWoNo());
        return vo;
    }

    /**
     * 汇总批量转单结果：成功条数按 items 中 success=true 统计，失败条数为剩余数量。
     */
    private MrpBatchResultVO buildBatchResult(List<MrpBatchItemVO> items) {
        MrpBatchResultVO result = new MrpBatchResultVO();
        int successCount = (int) items.stream()
                .filter(item -> Boolean.TRUE.equals(item.getSuccess()))
                .count();
        result.setSuccessCount(successCount);
        result.setFailCount(items.size() - successCount);
        result.setItems(items);
        return result;
    }

    /**
     * 分页查询 MRP 运算历史：只返回批次统计，不加载建议明细。
     */
    public PageResult<MrpRunVO> page(MrpRunQuery query) {
        Page<PrdMrpRun> page = new Page<>(query.getPageNo(), query.getPageSize());
        LambdaQueryWrapper<PrdMrpRun> wrapper = new LambdaQueryWrapper<PrdMrpRun>()
                .like(StringUtils.hasText(query.getKeyword()), PrdMrpRun::getRunNo, query.getKeyword())
                .ge(query.getDateFrom() != null, PrdMrpRun::getPlanDate, query.getDateFrom())
                .le(query.getDateTo() != null, PrdMrpRun::getPlanDate, query.getDateTo())
                .orderByDesc(PrdMrpRun::getCreateTime)
                .orderByDesc(PrdMrpRun::getId);

        prdMrpRunMapper.selectPage(page, wrapper);

        List<MrpRunVO> records = page.getRecords().stream()
                .map(run -> toRunVO(run, null))
                .toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), records);
    }

    /**
     * 查询 MRP 运算详情：批次统计 + 建议明细（含转单状态）。
     */
    public MrpRunVO getDetail(Long id) {
        PrdMrpRun run = prdMrpRunMapper.selectById(id);
        if (run == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "MRP 运算记录不存在");
        }
        List<PrdMrpSuggestion> suggestions = prdMrpSuggestionMapper.selectList(
                new LambdaQueryWrapper<PrdMrpSuggestion>()
                        .eq(PrdMrpSuggestion::getRunId, id)
                        .orderByAsc(PrdMrpSuggestion::getLineNo));
        return toRunVO(run, suggestions);
    }

    /**
     * 采购建议转单回写：采购订单由前端调用 trade 服务创建，创建成功后把单号回写到这里。
     * 条件更新 convert_status=0，保证同一条建议只能被标记一次。
     */
    @Transactional(rollbackFor = Exception.class)
    public void markConverted(Long suggestionId, MrpConvertDTO dto) {
        PrdMrpSuggestion suggestion = prdMrpSuggestionMapper.selectById(suggestionId);
        if (suggestion == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "MRP 建议不存在");
        }
        if (suggestion.getSuggestType() != TYPE_PURCHASE) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "生产建议请通过转生产工单接口处理");
        }

        int rows = prdMrpSuggestionMapper.update(null, new LambdaUpdateWrapper<PrdMrpSuggestion>()
                .eq(PrdMrpSuggestion::getId, suggestionId)
                .eq(PrdMrpSuggestion::getConvertStatus, CONVERT_NO)
                .set(PrdMrpSuggestion::getConvertStatus, CONVERT_YES)
                .set(PrdMrpSuggestion::getConvertType, TYPE_PURCHASE)
                .set(PrdMrpSuggestion::getConvertDocNo, dto.getDocNo())
                .set(PrdMrpSuggestion::getConvertTime, LocalDateTime.now()));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该建议已转单，请勿重复操作");
        }
    }

    /**
     * 落表：写入运算批次与建议明细，并把批次主键、建议行主键回填到返回结果。
     */
    private void persistRun(MrpRunDTO dto, boolean useStock, boolean useReserved, MrpResultVO result) {
        PrdMrpRun run = new PrdMrpRun();
        run.setRunNo(docNoService.nextMrpRunNo());
        run.setPlanDate(dto.getPlanDate());
        run.setDateTo(dto.getDateTo());
        run.setUseStock(useStock ? 1 : 0);
        run.setUseReserved(useReserved ? 1 : 0);
        run.setDemandOrderCount(result.getDemandOrderCount());
        run.setDemandCount(result.getDemandCount());
        run.setSuggestionCount(result.getSuggestionCount());
        run.setPurchaseCount(result.getPurchaseCount());
        run.setProduceCount(result.getProduceCount());
        run.setCreateBy(CURRENT_USER_ID);
        prdMrpRunMapper.insert(run);

        int lineNo = 1;
        for (MrpSuggestionVO vo : result.getSuggestions()) {
            PrdMrpSuggestion entity = new PrdMrpSuggestion();
            entity.setRunId(run.getId());
            entity.setLineNo(lineNo++);
            entity.setLevel(vo.getLevel());
            entity.setMaterialId(vo.getMaterialId());
            entity.setMaterialCode(vo.getMaterialCode() == null ? "" : vo.getMaterialCode());
            entity.setMaterialName(vo.getMaterialName() == null ? "" : vo.getMaterialName());
            entity.setSpec(vo.getSpec() == null ? "" : vo.getSpec());
            entity.setUnitName(vo.getUnitName() == null ? "" : vo.getUnitName());
            entity.setDemandQty(vo.getDemandQty());
            entity.setStockQty(vo.getStockQty());
            entity.setReservedQty(vo.getReservedQty());
            entity.setAvailableQty(vo.getAvailableQty());
            entity.setSuggestQty(vo.getSuggestQty());
            entity.setSuggestType(vo.getSuggestType());
            entity.setBomCode(vo.getBomCode());
            entity.setSource(vo.getSource() == null ? "" : vo.getSource());
            entity.setSupplierId(vo.getSupplierId() == null ? 0L : vo.getSupplierId());
            entity.setSupplierName(vo.getSupplierName() == null ? "" : vo.getSupplierName());
            entity.setSuggestPrice(vo.getSuggestPrice() == null ? ZERO : vo.getSuggestPrice());
            entity.setTaxRate(vo.getTaxRate() == null ? ZERO : vo.getTaxRate());
            entity.setConvertStatus(CONVERT_NO);
            prdMrpSuggestionMapper.insert(entity);

            vo.setId(entity.getId());
            vo.setConvertStatus(CONVERT_NO);
            vo.setConvertDocNo("");
        }

        result.setRunId(run.getId());
        result.setRunNo(run.getRunNo());
    }

    /**
     * 认领建议行：把 convert_status 从 0 改为 1，成功后才允许创建单据。
     * 条件更新保证并发点击时只有一个请求能认领成功。
     */
    private void claimSuggestion(Long suggestionId, int convertType, Long materialId) {
        PrdMrpSuggestion suggestion = prdMrpSuggestionMapper.selectById(suggestionId);
        if (suggestion == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "MRP 建议不存在");
        }
        if (suggestion.getSuggestType() != convertType) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "建议类型与转单操作不匹配");
        }
        if (materialId != null && !materialId.equals(suggestion.getMaterialId())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "物料与 MRP 建议不一致");
        }

        int rows = prdMrpSuggestionMapper.update(null, new LambdaUpdateWrapper<PrdMrpSuggestion>()
                .eq(PrdMrpSuggestion::getId, suggestionId)
                .eq(PrdMrpSuggestion::getConvertStatus, CONVERT_NO)
                .set(PrdMrpSuggestion::getConvertStatus, CONVERT_YES)
                .set(PrdMrpSuggestion::getConvertType, convertType)
                .set(PrdMrpSuggestion::getConvertTime, LocalDateTime.now()));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该建议已转单，请勿重复操作");
        }
    }

    /**
     * 转单完成后回写生成的单据号（转单类型已在认领时写入）。
     */
    private void completeConvert(Long suggestionId, String docNo) {
        prdMrpSuggestionMapper.update(null, new LambdaUpdateWrapper<PrdMrpSuggestion>()
                .eq(PrdMrpSuggestion::getId, suggestionId)
                .set(PrdMrpSuggestion::getConvertDocNo, docNo));
    }

    /**
     * 批次实体转 VO；suggestions 为 null 时不返回明细（列表页）。
     */
    private MrpRunVO toRunVO(PrdMrpRun run, List<PrdMrpSuggestion> suggestions) {
        MrpRunVO vo = new MrpRunVO();
        vo.setId(run.getId());
        vo.setRunNo(run.getRunNo());
        vo.setPlanDate(run.getPlanDate());
        vo.setDateTo(run.getDateTo());
        vo.setUseStock(run.getUseStock() != null && run.getUseStock() == 1);
        vo.setUseReserved(run.getUseReserved() != null && run.getUseReserved() == 1);
        vo.setDemandOrderCount(run.getDemandOrderCount());
        vo.setDemandCount(run.getDemandCount());
        vo.setSuggestionCount(run.getSuggestionCount());
        vo.setPurchaseCount(run.getPurchaseCount());
        vo.setProduceCount(run.getProduceCount());
        vo.setCreateTime(run.getCreateTime());
        if (suggestions != null) {
            vo.setSuggestions(suggestions.stream().map(this::toSuggestionVO).toList());
        }
        return vo;
    }

    /**
     * 建议实体转 VO，用于历史详情展示。
     */
    private MrpSuggestionVO toSuggestionVO(PrdMrpSuggestion entity) {
        MrpSuggestionVO vo = new MrpSuggestionVO();
        vo.setId(entity.getId());
        vo.setLevel(entity.getLevel());
        vo.setMaterialId(entity.getMaterialId());
        vo.setMaterialCode(entity.getMaterialCode());
        vo.setMaterialName(entity.getMaterialName());
        vo.setSpec(entity.getSpec());
        vo.setUnitName(entity.getUnitName());
        vo.setDemandQty(entity.getDemandQty());
        vo.setStockQty(entity.getStockQty());
        vo.setReservedQty(entity.getReservedQty());
        vo.setAvailableQty(entity.getAvailableQty());
        vo.setSuggestQty(entity.getSuggestQty());
        vo.setSuggestType(entity.getSuggestType());
        vo.setBomCode(entity.getBomCode());
        vo.setSource(entity.getSource());
        vo.setSupplierId(entity.getSupplierId());
        vo.setSupplierName(entity.getSupplierName());
        vo.setSuggestPrice(entity.getSuggestPrice());
        vo.setTaxRate(entity.getTaxRate());
        vo.setConvertStatus(entity.getConvertStatus());
        vo.setConvertType(entity.getConvertType());
        vo.setConvertDocNo(entity.getConvertDocNo());
        vo.setConvertTime(entity.getConvertTime());
        return vo;
    }

    /** 物料 ID 列表转英文逗号字符串，供 Feign 查询库存可用量 */
    private String joinIds(Set<Long> ids) {
        return ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    /** 物料名称，用于拼接需求来源说明 */
    private String materialName(Map<Long, MaterialOptionDTO> materialMap, Long materialId) {
        MaterialOptionDTO material = materialMap.get(materialId);
        return material == null ? String.valueOf(materialId) : material.getMaterialName();
    }

    /** Feign 结果解包：失败或空数据统一按空列表处理 */
    private <T> List<T> data(Result<List<T>> result) {
        return result == null || result.getData() == null ? List.of() : result.getData();
    }

    /** 需求节点：path 记录当前展开路径，用于环形 BOM 检测 */
    private record DemandNode(Long materialId, BigDecimal qty, int level, String source, Set<Long> path) {
    }

    /** 建议聚合：同一物料的多笔需求累加毛需求与净需求 */
    private static class SuggestionAgg {
        private BigDecimal demandQty = ZERO;
        private BigDecimal suggestQty = ZERO;
        private int level = Integer.MAX_VALUE;
        private Integer suggestType;
        private String bomCode;
        private final Set<String> sources = new LinkedHashSet<>();
    }
}
