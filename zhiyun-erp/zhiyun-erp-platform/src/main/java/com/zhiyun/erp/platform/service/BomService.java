package com.zhiyun.erp.platform.service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.api.dto.BomLineOptionDTO;
import com.zhiyun.erp.api.dto.BomOptionDTO;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.platform.dto.BomLineSaveDTO;
import com.zhiyun.erp.platform.dto.BomQuery;
import com.zhiyun.erp.platform.dto.BomSaveDTO;
import com.zhiyun.erp.platform.entity.Bom;
import com.zhiyun.erp.platform.entity.BomLine;
import com.zhiyun.erp.platform.entity.Material;
import com.zhiyun.erp.platform.entity.Unit;
import com.zhiyun.erp.platform.mapper.BomLineMapper;
import com.zhiyun.erp.platform.mapper.BomMapper;
import com.zhiyun.erp.platform.mapper.MaterialMapper;
import com.zhiyun.erp.platform.mapper.UnitMapper;
import com.zhiyun.erp.platform.vo.BomLineVO;
import com.zhiyun.erp.platform.vo.BomVO;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * BOM 服务：主表 + 明细的查询与维护。
 * 明细采用「全量替换」策略，修改时先删旧行再插新行，避免逐行比对带来的复杂度。
 */
@Service
@RequiredArgsConstructor
@DS("md")
public class BomService {

    /** 明细默认损耗率 */
    private static final BigDecimal DEFAULT_LOSS_RATE = BigDecimal.ZERO;

    private final BomMapper bomMapper;
    private final BomLineMapper bomLineMapper;
    private final MaterialMapper materialMapper;
    private final UnitMapper unitMapper;

    // ==================== 查询 ====================

    /**
     * BOM 分页查询。
     * keyword 需要同时匹配「BOM 编码」与「产出物料名称/编码」，但两张表不在一个 SQL 里 join，
     * 所以先按关键字查出可能的父件物料 ID，再拼成 OR 条件。
     */
    public PageResult<BomVO> page(BomQuery query) {
        LambdaQueryWrapper<Bom> wrapper = new LambdaQueryWrapper<>();

        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = escapeLike(query.getKeyword().trim());
            List<Long> materialIds = materialMapper.selectList(new LambdaQueryWrapper<Material>()
                            .like(Material::getMaterialCode, keyword)
                            .or()
                            .like(Material::getMaterialName, keyword))
                    .stream()
                    .map(Material::getId)
                    .toList();

            // 用 and 包住整组 OR，避免后续 eq 条件被 OR 吞掉
            wrapper.and(w -> {
                w.like(Bom::getBomCode, keyword);
                if (!materialIds.isEmpty()) {
                    w.or().in(Bom::getMaterialId, materialIds);
                }
            });
        }
        if (query.getMaterialId() != null) {
            wrapper.eq(Bom::getMaterialId, query.getMaterialId());
        }
        if (query.getStatus() != null) {
            wrapper.eq(Bom::getStatus, query.getStatus());
        }
        // 新版本的 BOM 排在前面
        wrapper.orderByDesc(Bom::getId);

        Page<Bom> page = new Page<>(query.getPageNo(), query.getPageSize());
        IPage<Bom> result = bomMapper.selectPage(page, wrapper);

        List<BomVO> vos = fillHead(result.getRecords());
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), vos);
    }

    /**
     * BOM 详情：头部 + 明细行。明细按 line_no 升序返回。
     */
    public BomVO getDetail(Long id) {
        Bom bom = bomMapper.selectById(id);
        if (bom == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "BOM 不存在或已删除");
        }

        List<BomLine> lines = bomLineMapper.selectList(new LambdaQueryWrapper<BomLine>()
                .eq(BomLine::getBomId, id)
                .orderByAsc(BomLine::getLineNo));

        BomVO vo = fillHead(List.of(bom)).get(0);
        vo.setLineCount(lines.size());
        vo.setLines(fillLines(lines));
        return vo;
    }

    /**
     * 启用 BOM 选项：供生产服务 MRP 运算使用。
     * 同一产出物料只保留生效日期最新的启用版本，避免多版本重复展开；
     * 明细一次 IN 查询后在内存分组，避免逐个 BOM 查明细造成 N+1。
     */
    @Cacheable(cacheNames = "bomOptions", key = "'all'")
    public List<BomOptionDTO> listOptions() {
        List<Bom> boms = bomMapper.selectList(new LambdaQueryWrapper<Bom>()
                .eq(Bom::getStatus, 1)
                .orderByDesc(Bom::getEffectiveDate)
                .orderByDesc(Bom::getId));
        if (boms.isEmpty()) {
            return new ArrayList<>();
        }

        // 同一物料只取生效日期最新（id 最大）的一条
        Map<Long, Bom> latestMap = new LinkedHashMap<>();
        for (Bom bom : boms) {
            latestMap.putIfAbsent(bom.getMaterialId(), bom);
        }

        List<Long> bomIds = latestMap.values().stream().map(Bom::getId).toList();
        Map<Long, List<BomLine>> lineMap = bomLineMapper.selectList(new LambdaQueryWrapper<BomLine>()
                        .in(BomLine::getBomId, bomIds)
                        .orderByAsc(BomLine::getLineNo))
                .stream()
                .collect(Collectors.groupingBy(BomLine::getBomId));

        List<BomOptionDTO> options = new ArrayList<>(latestMap.size());
        for (Bom bom : latestMap.values()) {
            BomOptionDTO option = new BomOptionDTO();
            option.setBomCode(bom.getBomCode());
            option.setMaterialId(bom.getMaterialId());
            option.setBomVersion(bom.getBomVersion());
            option.setLines(new ArrayList<>(lineMap.getOrDefault(bom.getId(), Collections.emptyList()).stream()
                    .map(line -> {
                        BomLineOptionDTO lineOption = new BomLineOptionDTO();
                        lineOption.setMaterialId(line.getMaterialId());
                        lineOption.setQtyPer(line.getQtyPer());
                        lineOption.setLossRate(line.getLossRate());
                        lineOption.setLineNo(line.getLineNo());
                        return lineOption;
                    })
                    .toList()));
            options.add(option);
        }
        return options;
    }

    // ==================== 写入 ====================

    /**
     * 新增 BOM：主表与明细在同一事务内完成，任一失败整体回滚。
     *
     * @return 新 BOM 主键
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "bomOptions", allEntries = true)
    public Long save(BomSaveDTO dto) {
        validateBase(dto, null);

        Bom bom = new Bom();
        bom.setBomCode(dto.getBomCode().trim());
        bom.setMaterialId(dto.getMaterialId());
        bom.setBomVersion(StringUtils.hasText(dto.getBomVersion()) ? dto.getBomVersion().trim() : "V1");
        bom.setEffectiveDate(dto.getEffectiveDate());
        bom.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        bom.setRemark(dto.getRemark());
        bom.setCreateBy(0L);
        bom.setUpdateBy(0L);
        bomMapper.insert(bom);

        insertLines(bom.getId(), dto.getLines());
        return bom.getId();
    }

    /**
     * 修改 BOM：更新头部后，删掉旧明细再插入新明细（全量替换）。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "bomOptions", allEntries = true)
    public void update(BomSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "修改 BOM 时 id 不能为空");
        }
        Bom existing = bomMapper.selectById(dto.getId());
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "BOM 不存在或已删除");
        }
        validateBase(dto, dto.getId());

        Bom bom = new Bom();
        bom.setId(dto.getId());
        bom.setBomCode(dto.getBomCode().trim());
        bom.setMaterialId(dto.getMaterialId());
        bom.setBomVersion(StringUtils.hasText(dto.getBomVersion()) ? dto.getBomVersion().trim() : "V1");
        bom.setEffectiveDate(dto.getEffectiveDate());
        bom.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        bom.setRemark(dto.getRemark());
        bom.setUpdateBy(0L);
        bomMapper.updateById(bom);

        bomLineMapper.delete(new LambdaQueryWrapper<BomLine>().eq(BomLine::getBomId, dto.getId()));
        insertLines(dto.getId(), dto.getLines());
    }

    /**
     * 删除 BOM：主表逻辑删除，明细物理删除（明细表无 deleted 字段）。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "bomOptions", allEntries = true)
    public void delete(Long id) {
        if (bomMapper.selectById(id) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "BOM 不存在或已删除");
        }
        bomMapper.deleteById(id);
        bomLineMapper.delete(new LambdaQueryWrapper<BomLine>().eq(BomLine::getBomId, id));
    }

    /**
     * 启用 / 停用 BOM。
     */
    @CacheEvict(cacheNames = "bomOptions", allEntries = true)
    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态只能是 0（停用）或 1（启用）");
        }
        Bom existing = bomMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "BOM 不存在或已删除");
        }
        Bom update = new Bom();
        update.setId(id);
        update.setStatus(status);
        update.setUpdateBy(0L);
        bomMapper.updateById(update);
    }

    // ==================== 内部方法 ====================

    /**
     * 头部与明细的公共校验：编码唯一、父件与子件合法性、子件不能重复、不能自引用。
     *
     * @param selfId 修改时传入自身 id，编码唯一校验时排除自己
     */
    private void validateBase(BomSaveDTO dto, Long selfId) {
        // 1. bom_code 唯一
        LambdaQueryWrapper<Bom> codeWrapper = new LambdaQueryWrapper<Bom>().eq(Bom::getBomCode, dto.getBomCode().trim());
        if (selfId != null) {
            codeWrapper.ne(Bom::getId, selfId);
        }
        if (bomMapper.selectCount(codeWrapper) > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "BOM 编码 " + dto.getBomCode() + " 已存在");
        }

        // 2. 父件必须存在且启用
        Material parent = materialMapper.selectById(dto.getMaterialId());
        if (parent == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "产出物料不存在或已删除");
        }
        if (parent.getStatus() != 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "产出物料「" + parent.getMaterialName() + "」已停用");
        }

        // 3. 子件不能重复、不能等于父件
        Set<Long> childIds = new HashSet<>();
        for (BomLineSaveDTO line : dto.getLines()) {
            if (line.getMaterialId().equals(dto.getMaterialId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "子件不能与产出物料相同");
            }
            if (!childIds.add(line.getMaterialId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "同一 BOM 内子件不能重复：" + line.getMaterialId());
            }
        }

        // 4. 所有子件必须存在且启用（一次性批量校验，避免逐行查库）
        List<Material> children = materialMapper.selectBatchIds(childIds);
        if (children.size() != childIds.size()) {
            Set<Long> found = children.stream().map(Material::getId).collect(Collectors.toSet());
            List<Long> missing = childIds.stream().filter(childId -> !found.contains(childId)).toList();
            throw new BusinessException(ResultCode.BAD_REQUEST, "子件物料不存在或已删除：" + missing);
        }
        children.stream()
                .filter(child -> child.getStatus() != 1)
                .findFirst()
                .ifPresent(child -> {
                    throw new BusinessException(ResultCode.BAD_REQUEST, "子件物料「" + child.getMaterialName() + "」已停用");
                });
    }

    /**
     * 批量插入明细，lineNo 缺省时按提交顺序从 1 编号。
     */
    private void insertLines(Long bomId, List<BomLineSaveDTO> lines) {
        for (int i = 0; i < lines.size(); i++) {
            BomLineSaveDTO dto = lines.get(i);
            BomLine line = new BomLine();
            line.setBomId(bomId);
            line.setMaterialId(dto.getMaterialId());
            line.setQtyPer(dto.getQtyPer());
            line.setLossRate(dto.getLossRate() == null ? DEFAULT_LOSS_RATE : dto.getLossRate());
            line.setLineNo(dto.getLineNo() == null ? i + 1 : dto.getLineNo());
            line.setRemark(dto.getRemark());
            bomLineMapper.insert(line);
        }
    }

    /**
     * 填充头部展示字段：父件编码/名称/单位 + 明细条数。
     * 明细条数用一次 selectList 后在内存分组，避免每个 BOM 单独 count 造成 N+1。
     */
    private List<BomVO> fillHead(List<Bom> boms) {
        if (boms.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> materialIds = boms.stream().map(Bom::getMaterialId).collect(Collectors.toSet());
        Map<Long, Material> materialMap = materialIds.isEmpty()
                ? Collections.emptyMap()
                : materialMapper.selectBatchIds(materialIds).stream()
                .collect(Collectors.toMap(Material::getId, Function.identity(), (a, b) -> a));

        // 单位名称：只查用到的单位
        Set<Long> unitIds = materialMap.values().stream().map(Material::getUnitId).collect(Collectors.toSet());
        Map<Long, Unit> unitMap = unitIds.isEmpty()
                ? Collections.emptyMap()
                : unitMapper.selectBatchIds(unitIds).stream()
                .collect(Collectors.toMap(Unit::getId, Function.identity(), (a, b) -> a));

        // 明细条数：一次查出当前页所有 BOM 的明细，再按 bomId 分组计数
        List<Long> bomIds = boms.stream().map(Bom::getId).toList();
        Map<Long, Long> lineCountMap = bomLineMapper.selectList(new LambdaQueryWrapper<BomLine>()
                        .select(BomLine::getBomId)
                        .in(BomLine::getBomId, bomIds))
                .stream()
                .collect(Collectors.groupingBy(BomLine::getBomId, Collectors.counting()));

        List<BomVO> vos = new ArrayList<>(boms.size());
        for (Bom bom : boms) {
            BomVO vo = new BomVO();
            vo.setId(bom.getId());
            vo.setBomCode(bom.getBomCode());
            vo.setMaterialId(bom.getMaterialId());
            Material material = materialMap.get(bom.getMaterialId());
            if (material != null) {
                vo.setMaterialCode(material.getMaterialCode());
                vo.setMaterialName(material.getMaterialName());
                Unit unit = unitMap.get(material.getUnitId());
                vo.setUnitName(unit == null ? null : unit.getUnitName());
            }
            vo.setBomVersion(bom.getBomVersion());
            vo.setEffectiveDate(bom.getEffectiveDate());
            vo.setStatus(bom.getStatus());
            vo.setRemark(bom.getRemark());
            vo.setLineCount(lineCountMap.getOrDefault(bom.getId(), 0L).intValue());
            vo.setCreateTime(bom.getCreateTime());
            vo.setUpdateTime(bom.getUpdateTime());
            vos.add(vo);
        }
        return vos;
    }

    /**
     * 明细补全子件展示字段（编码/名称/规格/单位）。
     */
    private List<BomLineVO> fillLines(List<BomLine> lines) {
        if (lines.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> materialIds = lines.stream().map(BomLine::getMaterialId).collect(Collectors.toSet());
        Map<Long, Material> materialMap = materialMapper.selectBatchIds(materialIds).stream()
                .collect(Collectors.toMap(Material::getId, Function.identity(), (a, b) -> a));

        Set<Long> unitIds = materialMap.values().stream().map(Material::getUnitId).collect(Collectors.toSet());
        Map<Long, Unit> unitMap = unitIds.isEmpty()
                ? Collections.emptyMap()
                : unitMapper.selectBatchIds(unitIds).stream()
                .collect(Collectors.toMap(Unit::getId, Function.identity(), (a, b) -> a));

        List<BomLineVO> vos = new ArrayList<>(lines.size());
        for (BomLine line : lines) {
            BomLineVO vo = new BomLineVO();
            vo.setId(line.getId());
            vo.setMaterialId(line.getMaterialId());
            Material material = materialMap.get(line.getMaterialId());
            if (material != null) {
                vo.setMaterialCode(material.getMaterialCode());
                vo.setMaterialName(material.getMaterialName());
                vo.setSpec(material.getSpec());
                Unit unit = unitMap.get(material.getUnitId());
                vo.setUnitName(unit == null ? null : unit.getUnitName());
            }
            vo.setQtyPer(line.getQtyPer());
            vo.setLossRate(line.getLossRate());
            vo.setLineNo(line.getLineNo());
            vo.setRemark(line.getRemark());
            vos.add(vo);
        }
        return vos;
    }

    /**
     * LIKE 通配符转义：把用户输入中的 % _ \ 转成字面量。
     */
    private static String escapeLike(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return keyword;
        }
        return keyword.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
