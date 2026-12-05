# FMEA-RCM 设备维护标准一体化工具

[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

面向制造业设备维护的**本地化轻量工具**：设备 → BOM → FMEA → RCM → 维护策略 → 四类维护标准（点检/巡检/润滑/保养）全链路一键完成，快速确定维护项点、标准与周期。数据留在企业本地，不上云。

## 功能模块

| 模块 | 说明 |
|---|---|
| 设备与 BOM | 设备台账、部件层级、主数据导入 |
| FMEA 分析 | 失效模式与影响分析，S/O/D 评分与 RPN 风险分级，按部件查询、服务端分页、批量/自动转 RCM |
| RCM 决策 | 7 步决策向导（后果/安环/隐蔽/征兆/P-F/适用性/策略），决策依据与周期校验 |
| 维护策略 | 任务类型、目标部位、周期与依据，支持周期调整留痕 |
| 维护标准 | 四类标准正文 + SOP + 巡检路线 + 试运行 + 模板套用 |
| 数据交换 | Excel 两阶段导入、种子包导出/预检/提交、各类导出 |

主线操作收敛为「一键完成」：FMEA → RCM → 策略 → 标准，各环节校验照常执行，允许编制人自行完成。

## 技术栈

- 后端：Java 17 / Spring Boot 3.5 / MyBatis-Plus / Sa-Token / Flyway / MySQL 8 / Redis 7
- 前端：Vue 3 / TypeScript / Vite 5 / Element Plus / vxe-table
- 构建：Maven 多模块（`fmeca-common` / `fmeca-framework` / `fmeca-biz` / `fmeca-admin`）+ 独立 Vite 前端

## 目录

```
docs/          需求、数据模型、技术方案、任务卡、UI 设计
fmeca-server/  Maven 多模块后端
fmeca-ui/      Vue 3 前端
deploy/        本地化部署脚本与配置
import-samples/ Excel 导入样本
```

## 快速启动

```bash
# 后端（先 install 再 run，否则会取到旧 jar）
cd fmeca-server
mvn install -DskipTests
mvn -pl fmeca-admin spring-boot:run

# 前端
cd fmeca-ui
npm install
npm run dev
```

默认账号：`admin / admin123`。数据库脚本由 Flyway 自动执行，MySQL 库需使用 `utf8mb4_0900_ai_ci` 排序规则。

## 开源协议

本项目采用 [Apache License 2.0](LICENSE)。

Copyright 2026 西安联数智维科技有限公司

允许商用、闭源交付、修改与集成，不要求下游开源；分发时须保留版权声明、变更标注与 [NOTICE](NOTICE) 中的归属声明。提供明确的专利授权与专利报复条款，不提供任何明示担保。项目名称、Logo 与企业字号的使用边界见 [TRADEMARKS.md](TRADEMARKS.md)（Apache 2.0 不授予商标权）。

- 协议全文：[LICENSE](LICENSE)
- 归属声明：[NOTICE](NOTICE)
- 商标政策：[TRADEMARKS.md](TRADEMARKS.md)
- 版权说明：[docs/06-开源协议与版权.md](docs/06-开源协议与版权.md)
