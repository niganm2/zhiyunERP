# 性能优化任务清单

> 对应规格：[spec.md](file:///d:/JAVA/code/ERP/spec.md)

## T1 共享 Redis 缓存基础设施
- [x] `zhiyun-erp-common/pom.xml` 增加可选 `spring-boot-starter-data-redis`
- [x] 新建 `com.zhiyun.erp.common.cache.RedisCacheConfig`（`@EnableCaching` + `RedisCacheManager`，JavaTimeModule、默认类型信息、`erp:cache:` 前缀、默认 TTL 10min、`front*` 60s）

## T2 平台服务读缓存
- [x] `MaterialService`：`page/getDetail/listOptions/categoryTree` 加 `@Cacheable`；`save/update/changeStatus/delete` 加 `@CacheEvict`
- [x] `MaterialService.page` 的 `records` 与 `listOptions` 返回值包 `new ArrayList<>()`
- [x] `UnitService.listEnabled` + 写方法
- [x] `SupplierService.listEnabled` + 写方法
- [x] `CustomerService.listEnabled` + 写方法
- [x] `WarehouseService.listEnabled`
- [x] `LocationService.listEnabled(Long)`
- [x] `BomService.listOptions` + 写方法；`BomOptionDTO.lines` 改为 `ArrayList`
- [x] `CategoryService` 写方法失效 `categoryTree` + `materialPage`

## T3 库存服务跨服务选项缓存
- [x] 新建 `inventory/service/PlatformDataCacheService`（物料/仓库/货位，`front*` 缓存，60s）
- [x] `StockQueryService` 三个 `load*Map` 改走缓存组件

## T4 生产服务跨服务选项缓存
- [x] 新建 `production/service/PlatformDataCacheService`（BOM/物料/供应商价格）
- [x] `MrpService` 4 处 `platformClient.*` 替换为缓存组件

## T5 配置调优
- [x] platform `application-dev.yml`：两个数据源 Hikari 10→30、idle 2→5
- [x] inventory / trade / production `application-dev.yml`：同上
- [x] 4 个服务 `application.yml`：`log-impl` → `NoLoggingImpl`

## T6 编译与重启
- [x] `mvn -DskipTests install/package`
- [x] 停止旧进程（8081~8084；网关 8080 未改动，保持运行）
- [x] 4 个服务 `java -cp` 后台启动，日志落 `%TEMP%\erp-run\*.log`
- [x] 8081~8084 端口监听正常、登录成功
- [x] 修复 SpEL `#query` 依赖参数名的问题（改为 `#p0` 位置参数）

## T7 正确性与回归
- [x] 缓存冒烟：物料分页/详情/选项/分类树/库存分页/采购分页均 `code=200`，含 `LocalDateTime` 字段反序列化正常
- [x] 一致性冒烟：新建→选项立即可见；修改→新值；删除→不残留
- [x] Redis 键确认：db2 平台缓存 6 个键、db3 库存 3 个键、db5 生产 3 个键
- [x] smoke 回归 57/59，失败 2 项与优化前完全一致（D3 缺参返回 500）

## T8 性能复测与对比
- [x] `python perf_baseline.py 性能基线_优化后.json`
- [x] 清理 `PF`、`CK` 开头临时物料
- [x] 逐项对比（串行/并发/混合/突发/资源）
- [x] 更新 `ERP接口测试报告.md` 新增「六、性能优化与复测对比」

## 结果偏差说明
- 库存分页实测 13.99ms，未达到规格预期的 ≤10ms（目标达成度约 76%），但相对优化前下降 54.4%，剩余耗时已不在 Feign 与 SQL 上。
- 登录 134ms → 73ms 主要来自关闭 SQL 控制台日志与测量环境差异，不作为缓存收益计入。
