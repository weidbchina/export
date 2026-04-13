---
name: "oracle-exporter-core"
description: "Adds user-provided SQL into an export task quickly. Invoke when user asks to '把这个SQL加入下载任务' or similar one-step SQL-to-task requests."
---

# Oracle SQL 加入下载任务 Skill（精简版）

## 目标

只做一件事：把用户给的 SQL 加入一个可执行的下载任务。

## 触发条件

当用户表达类似诉求时触发：

- “帮我把这个SQL加到下载任务里”
- “把这段查询建成导出任务”
- “用这个SQL创建一个可下载任务”

## 输入

必须输入：

- `sqlText`：用户提供的 SQL

可选输入：

- `taskName`：任务名，不传则自动生成
- `connectionName` 或 `connectionId`：指定连接
- `outputDir`：导出目录，不传走系统默认
- `filePrefix`：文件名前缀，不传按任务名生成
- `exportType`：`XLSX` 或 `CSV`，默认 `XLSX`
- `maxRowsPerFile`：默认 `1000000`
- `autoRun`：是否创建后立即执行，默认 `false`

## 执行步骤

1. 规范化 SQL（去尾分号、去多余空白）。
2. 校验 SQL 为查询用途（只接受可导出的 SELECT 场景）。
3. 定位连接：
   - 有 `connectionId` 直接用；
   - 否则按 `connectionName` 查；
   - 若仍无结果，返回“需要先配置连接”。
4. 组装任务参数并调用 `POST /tasks/save`。
5. 若 `autoRun=true`，调用 `POST /tasks/run/{id}`。
6. 返回任务结果摘要。

## 输出

固定返回：

- `status`：`success` / `failed`
- `taskId`
- `taskName`
- `connectionId`
- `nextAction`：下一步建议（例如“立即执行”或“查看进度”）

若失败，返回：

- `errorMessage`
- `fixSuggestion`

## 使用约束

- 不记录、不过滤输出数据库密码。
- 连接不存在时不猜测，直接提示用户先配置连接。
- 任务同名时允许创建，由后端 id 区分。

## 一句话策略

收到 SQL -> 找连接 -> 存任务 -> 可选立即执行。
