# 智云 ERP 性能优化规格（Redis 缓存 + 基础设施调优 + 复测对比）

## 1. 目标

1. 对「修改频率低」的主数据查询引入 Redis 缓存，减少 MySQL 直查与跨服务 Feign 调用。
2. 做若干低风险基础设施优化（连接池、MyBatis SQL 日志）。
3. 优化后用同一脚本复测，与 `性能基线_优化前.json` 逐项对比，并把结果写入测试报告。

## 2. 范围与非目标

**做**：平台主数据读缓存、库存/生产服务的跨服务选项缓存、Hikari 调参、关闭 SQL stdout 日志、性能复测与报告更新。

**不做**：
- 不改业务语义与已知缺陷（D1 权限、D2 BOM 删除校验、D3 全局异常、D9 CORS、D10 actuator 等）。
- 不做 DDL / 加索引：现有索引已覆盖（`md_material` uk_material_code/idx_category/idx_name；`inv_stock` uk_stock(material_id,warehouse_id,location_id)/idx_warehouse；`pur_order` uk_po_no/idx_supplier/idx_status_date）。
- 不缓存交易单据、库存余额等高频变动数据。
- 不在 trade 服务缓存主数据（其 `save/update` 复用同一方法做存在性校验，缓存会造成「刚建的主数据不能用」）。

## 3. 现状数据（优化前基线）

| 接口 | 平均 | P95 | 主要成本 |
| --- | --- | --- | --- |
| 登录 | 133.99ms | 139.66ms | BCrypt（不改） |
| 物料分页 | 14.40ms | 16.14ms | 2 次 SQL + 2 次字典批查 + SQL 日志 |
| 物料详情 | 9.24ms | 10.65ms | 1 次 SQL + 2 次字典批查 |
| 库存分页 | 30.66ms | 34.28ms | 3 次 Feign 补名称 + 分页 SQL |
| 采购订单分页 | 19.75ms | 25.94ms | 分页 + 明细统计 + 1 次 Feign |
| MRP 运算 | 59.09ms | 65.82ms | 4 次远程调用 + 内存计算 + 落库 |

并发（物料分页）：1/10/30/60 线程 TPS = 70.2 / 396.0 / 498.9 / 482.2，60 线程 P99 225.59ms。

## 4. 设计决策

| 编号 | 决策 | 理由 |
| --- | --- | --- |
| C1 | 共享缓存配置放 `erp-common`（`@EnableCaching` + `RedisCacheManager`），各业务服务自动生效 | 避免 4 份重复配置；`@ConditionalOnClass` 保证无 Redis 环境不加载 |
| C2 | 序列化用 `GenericJackson2JsonRedisSerializer` + 自建 `ObjectMapper`（注册 `JavaTimeModule`、开启默认类型信息、关闭时间戳） | 需要还原具体类型；VO 含 `LocalDateTime` 字段，必须注册 JavaTimeModule |
| C3 | 所有被缓存返回值统一用 `ArrayList` 包装，禁止 `List.of()` / `Stream.toList()` 直接进缓存 | Jackson 无法反序列化 `java.util.ImmutableCollections$ListN` |
| C4 | 默认 TTL 10 分钟；跨服务选项缓存（`front*`）单独 TTL 60 秒 | 平台侧写操作会即时失效，TTL 只是兜底；跨服务无广播失效，用短 TTL 限制脏读窗口 |
| C5 | 平台侧写操作使用 `@CacheEvict(allEntries = true)` | 主数据写频率极低，且缓存键数量少，`clear()` 成本可接受 |
| C6 | 缓存 key 显式 SpEL，避免默认 `SimpleKey` 依赖 POJO `toString()` | 可读、可控 |
| C7 | 库存/生产用新建 `PlatformDataCacheService` 组件缓存 Feign 结果 | `@Cacheable` 需走代理，原私有方法无法自调用生效 |
| C8 | MyBatis `log-impl` 改为 `NoLoggingImpl` | 每条 SQL `System.out` 同步打印，是纯 I/O 损耗；改回一行即可恢复 |

## 5. 变更清单（逐文件）

### 5.1 `zhiyun-erp-common`

**文件**：`zhiyun-erp/zhiyun-erp-common/pom.xml`
- 新增可选依赖 `spring-boot-starter-data-redis`（`<optional>true</optional>`），仅用于编译共享缓存配置。

**新建**：`zhiyun-erp/zhiyun-erp-common/src/main/java/com/zhiyun/erp/common/cache/RedisCacheConfig.java`
- `@Configuration @EnableCaching @ConditionalOnClass(RedisConnectionFactory.class)`。
- Bean `CacheManager`（`@ConditionalOnMissingBean`）：
  - key 序列化 `StringRedisSerializer`，value 序列化 `GenericJackson2JsonRedisSerializer`（自建 ObjectMapper：`JavaTimeModule`、`activateDefaultTyping(NON_FINAL, As.PROPERTY)`、`WRITE_DATES_AS_TIMESTAMPS=false`）。
  - `disableCachingNullValues()`，key 前缀 `erp:cache:`。
  - 默认 TTL `Duration.ofMinutes(10)`。
  - 初始化配置：`frontMaterialOptions` / `frontWarehouseOptions` / `frontLocationOptions` / `frontBomOptions` / `frontSupplierPriceDefaults` → TTL `Duration.ofSeconds(60)`。

### 5.2 `zhiyun-erp-platform`

| 文件 | 方法 | 注解 |
| --- | --- | --- |
| `service/MaterialService.java` | `page(MaterialQuery)` | `@Cacheable(cacheNames="materialPage", key="#query.keyword+':'+#query.categoryId+':'+#query.materialType+':'+#query.status+':'+#query.pageNo+':'+#query.pageSize")` |
| 同上 | `getDetail(Long)` | `@Cacheable(cacheNames="materialDetail", key="#id")` |
| 同上 | `listOptions()` | `@Cacheable(cacheNames="materialOptions", key="'all'")` |
| 同上 | `categoryTree()` | `@Cacheable(cacheNames="categoryTree", key="'all'")` |
| 同上 | `save/update/changeStatus/delete` | `@CacheEvict(cacheNames={"materialPage","materialDetail","materialOptions","categoryTree"}, allEntries=true)` |
| `service/UnitService.java` | `listEnabled()` | `@Cacheable(cacheNames="unitOptions", key="'all'")` |
| 同上 | `save/update/delete/changeStatus` | `@CacheEvict(cacheNames="unitOptions", allEntries=true)` |
| `service/SupplierService.java` | `listEnabled()` | `@Cacheable(cacheNames="supplierOptions", key="'all'")` |
| 同上 | `save/update/changeStatus/delete` | `@CacheEvict(cacheNames="supplierOptions", allEntries=true)` |
| `service/CustomerService.java` | `listEnabled()` | `@Cacheable(cacheNames="customerOptions", key="'all'")` |
| 同上 | `save/update/changeStatus/delete` | `@CacheEvict(cacheNames="customerOptions", allEntries=true)` |
| `service/WarehouseService.java` | `listEnabled()` | `@Cacheable(cacheNames="warehouseOptions", key="'all'")`（无写接口，靠 TTL） |
| `service/LocationService.java` | `listEnabled(Long)` | `@Cacheable(cacheNames="locationOptions", key="#warehouseId==null?'all':#warehouseId.toString()")` |
| `service/BomService.java` | `listOptions()` | `@Cacheable(cacheNames="bomOptions", key="'all'")` |
| 同上 | `save/update/delete/changeStatus`（实际存在的写方法） | `@CacheEvict(cacheNames="bomOptions", allEntries=true)` |
| `service/CategoryService.java` | `save/update/delete/changeStatus` | `@CacheEvict(cacheNames={"categoryTree","materialPage"}, allEntries=true)` |

补充：
- `MaterialService.page` 返回前把 `records` 包成 `new ArrayList<>(...)`；`listOptions()` 包成 `new ArrayList<>(...)`；`getDetail` 单对象无需处理。
- `BomService.listOptions()` 内若 `BomOptionDTO.lines` 由 `toList()/List.of()` 生成，改为 `new ArrayList<>(...)`。

### 5.3 `zhiyun-erp-inventory`

**新建**：`service/PlatformDataCacheService.java`
- 注入 `PlatformClient`，提供：
  - `@Cacheable(cacheNames="frontMaterialOptions", key="'all'") List<MaterialOptionDTO> materialOptions()`
  - `@Cacheable(cacheNames="frontWarehouseOptions", key="'all'") List<WarehouseDTO> warehouseOptions()`
  - `@Cacheable(cacheNames="frontLocationOptions", key="#warehouseId==null?'all':#warehouseId.toString()") List<LocationOptionDTO> locationOptions(Long warehouseId)`
- 返回值统一 `new ArrayList<>(...)`，空结果返回 `new ArrayList<>()`。

**修改**：`service/StockQueryService.java`
- 注入 `PlatformDataCacheService`，`loadMaterialMap/loadWarehouseMap/loadLocationMap` 改调缓存组件（保留私有方法签名，内部替换数据来源即可）。
- 仅影响展示补齐，不参与写入校验，60 秒脏读窗口可接受。

### 5.4 `zhiyun-erp-production`

**新建**：`service/PlatformDataCacheService.java`
- `@Cacheable(cacheNames="frontMaterialOptions", key="'all'") List<MaterialOptionDTO> materialOptions()`
- `@Cacheable(cacheNames="frontBomOptions", key="'all'") List<BomOptionDTO> bomOptions()`
- `@Cacheable(cacheNames="frontSupplierPriceDefaults", key="#date==null?'today':#date") List<SupplierPriceDefaultDTO> supplierPriceDefaults(String date)`

**修改**：`service/MrpService.java`
- 第 147、149、152、568 行的 `platformClient.*` 调用替换为对应缓存组件方法。
- 其余 `tradeClient` / `inventoryClient` 调用保持不变（实时性要求高）。

### 5.5 配置调优（4 个业务服务）

| 文件 | 变更 |
| --- | --- |
| `zhiyun-erp-platform/src/main/resources/application-dev.yml` | `master.hikari` 与 `md.hikari`：`maximum-pool-size: 10→30`，`minimum-idle: 2→5` |
| `zhiyun-erp-inventory/src/main/resources/application-dev.yml` | `maximum-pool-size: 10→30`，`minimum-idle: 2→5` |
| `zhiyun-erp-trade/src/main/resources/application-dev.yml` | 同上 |
| `zhiyun-erp-production/src/main/resources/application-dev.yml` | 同上 |
| `zhiyun-erp-platform/src/main/resources/application.yml` | `mybatis-plus.configuration.log-impl` → `org.apache.ibatis.logging.nologging.NoLoggingImpl` |
| `zhiyun-erp-inventory/src/main/resources/application.yml` | 同上 |
| `zhiyun-erp-trade/src/main/resources/application.yml` | 同上 |
| `zhiyun-erp-production/src/main/resources/application.yml` | 同上 |

> `zhiyun-erp-gateway` 无数据库与 MyBatis，不改。

### 5.6 测试报告更新

**文件**：`d:\JAVA\code\ERP\ERP接口测试报告.md`
- 在「五、性能基线（优化前）」之后新增「六、性能优化与复测对比」，包含：
  - 优化项清单与代码位置；
  - 优化前后串行延迟对比表（含变化百分比）；
  - 并发阶梯对比（TPS、P95/P99）；
  - 混合读写与突发对比；
  - 结论与残余风险（缓存 TTL 脏读窗口、混合写场景缓存命中率下降）。

## 6. 缓存一致性说明

| 缓存 | 失效方式 | 最坏脏读窗口 |
| --- | --- | --- |
| `materialPage` / `materialDetail` / `materialOptions` / `categoryTree` / `unitOptions` / `supplierOptions` / `customerOptions` / `bomOptions` | 平台写操作即时 `@CacheEvict(allEntries)` | 0（同进程内） |
| `warehouseOptions` / `locationOptions` | 无写接口，仅 TTL | 10 分钟 |
| `front*`（跨服务） | 仅 TTL | 60 秒 |

## 7. 验证步骤

1. 编译：`mvn -q -DskipTests -pl zhiyun-erp-common,zhiyun-erp-api,zhiyun-erp-platform,zhiyun-erp-inventory,zhiyun-erp-trade,zhiyun-erp-production -am package`。
2. 重启 5 个服务（先停 PID 15616/7408/26416/27640/20556），`java -jar` 后台启动，日志落文件。
3. `GET /health` × 5 全部 200；登录成功。
4. 缓存冒烟：同一接口连打 3 次，第 2 次起延迟应明显下降且返回 `code=200`（验证反序列化正确，尤其含 `LocalDateTime` 的物料分页/详情）。
5. 一致性冒烟：新建物料 → 立即查分页/详情/options 可见；修改后再查为新值；删除后不可见。
6. 回归：跑 `smoke` 脚本确认主流程无 400/500。
7. 性能复测：`python perf_baseline.py 性能基线_优化后.json`。
8. 清理压测产生的 `PF` 开头临时物料。
9. 生成对比表并写入报告。

## 8. 回滚方案

- 缓存：删除各 `@Cacheable/@CacheEvict` 注解即可；共享配置类可保留（无注解不生效）。
- 配置：`maximum-pool-size` 与 `log-impl` 均为单行改动，可直接回退。

## 9. 预期效果（用于验收判断）

| 指标 | 优化前 | 预期优化后 |
| --- | --- | --- |
| 物料分页（串行） | 14.40ms | ≤ 6ms |
| 物料详情（串行） | 9.24ms | ≤ 4ms |
| 库存分页（串行） | 30.66ms | ≤ 10ms |
| 采购订单分页 | 19.75ms | ≤ 15ms（仅日志/连接池收益） |
| MRP 运算 | 59.09ms | ≤ 40ms |
| 物料分页 60 线程 P99 | 225.59ms | 下降 |
| 混合读写总 TPS | 404.4 | 不劣化（写操作触发失效，命中率天然偏低） |

> 登录 134ms 由 BCrypt 决定，预期不变，不纳入验收。
