# INSIGHT_SPEC — 洞察引擎规则规格（双端单一事实源）

> 本文件定义 `InsightEngine` 的**确定性规则**。两端各自实现，但必须遵守同一份规格，对同一份输入产出逐字段一致的 `[InsightCard]`（对拍测试，R9）。
> 红线：R5 不诊断不开方 / R6 禁因果词 / R7 含转介出口 / R8 评分不驱动行为。任何输出文字只能来自 `docs/INSIGHT_TEMPLATES.md` 的预审模板，引擎只填数值占位，**绝不自由生成自然语言**。

## 1. 设计原则
- **纯函数**：`InsightEngine.generate(input) -> [InsightCard]`，无 IO、无副作用、无平台依赖（AD2）。输入是记录快照 + 当前日期 + 时区。
- **只摆共现，不连因果**：所有卡片描述「在相近的时间一起出现」或「与你的平时相比」，永远不暗示一个导致另一个。
- **确定性**：同输入同输出。排序、取整、阈值全部写死在本规格，无随机、无时间相关的隐式状态（now 显式传入）。
- **可降级**：数据不足时不出卡片（返回空），绝不硬凑。

## 2. 输入契约（InsightInput）
```
InsightInput {
  checkIns:    [DailyCheckIn]
  episodes:    [AnxietyEpisode]
  medications: [MedicationLog]
  sleeps:      [SleepSession]
  frictions:   [StudyFrictionLog]
  today:       LocalDate      // 显式传入，归日基准
  zone:        ZoneId/TimeZone
}
```
归日：发作/用药按 startTime/time 归日；睡眠用现有 `SleepSessionAggregator.attributionDate`（跨午夜归醒来日）。

## 3. 输出契约（InsightCard）
```
InsightCard {
  id:           String       // 确定性：templateId + 主时间窗起始日，保证两端同 ID、可去重
  templateId:   String       // 对应 INSIGHT_TEMPLATES.md 的模板键
  category:     cooccurrence | baseline | descriptive
  windowStart:  LocalDate
  windowEnd:    LocalDate
  involvedTypes:[String]      // 参与的数据类型：sleep/anxiety/medication/checkin/friction
  params:       Map<String,String>  // 模板占位填充值（已格式化的字符串）
  severity:     info          // 永远 info；不分级、不报警（守 R8）
}
```
卡片**不含**渲染后的最终文案——文案在展示层用 templateId+params 查模板渲染，保证文案改动只动模板表。

## 4. 规则集（R-系列，每条给确定性算法）

### R-COOC-1 睡眠短 × 焦虑发作 共现（最高合规风险，模板 cooccurrence.sleep_anxiety）
- 统计窗：`today` 往前 30 天（含今天，闭区间 [today-29, today]）。
- 个人睡眠基线：窗内每个「睡眠归属日」的当日总有效睡眠分钟（`SleepSessionAggregator.totalMinutes` 按日聚合）。取这些日值的**中位数** `M`（min 7 个有睡眠数据的日子，否则不出卡）。
- 「睡眠短的夜」：某归属日总睡眠 < `M * 0.85`（即低于个人中位 15%）。
- 「发作日」：该日有 ≥1 条 AnxietyEpisode。
- 共现命中：存在 ≥ `3` 个日子，既是「睡眠短的夜」又在其 **±1 天**内（即 d-1,d,d+1 任一）有发作日。
- 命中 → 出 1 张卡：windowStart/End=统计窗，involvedTypes=[sleep,anxiety]，params={ nights: 命中天数 }。
- **不命中不出卡**。每窗最多 1 张此类卡。

### R-BASE-1 本周比平时安静/吵（模板 baseline.calmer_week / baseline.busier_week）
- 近 7 天发作次数 `c7`（[today-6,today]）。
- 基线：近 30 天发作总数 / 30 * 7 = 周均 `avg7`（min：30 天内有 ≥10 天有任意记录，否则不出）。
- `c7 < avg7 * 0.7` → calmer_week，params={ n: c7 }。
- `c7 > avg7 * 1.3` → busier_week，params={ n: c7 }。
- 否则不出（在常态区间，不打扰）。

### R-DESC-1 本周描述性概览（模板 descriptive.weekly_summary）
- 窗 [today-6,today]。无条件生成（只要窗内有 ≥1 条任意记录）。
- params={ n: 发作次数, h: 平均每日睡眠小时数(1位小数), m: 用药次数 }。h 用有睡眠记录的天的平均；无睡眠数据则 h="—"。
- involvedTypes 按实际有数据的类型填。

### R-DESC-2 记录连续性里程碑（模板 descriptive.streak，服务 B7 的一部分）
- 「记录日」= 当天有任意一类记录。
- 计算到 today 为止的当前连续记录天数 `streak`。
- `streak ∈ {7, 14, 30, 60, 100}` 恰好命中其一 → 出卡 params={ days: streak }。非恰好命中不出（避免天天弹）。

## 5. 排序与去重
- 输出按 category 优先级排序：cooccurrence > baseline > descriptive，同类按 windowStart 倒序，再按 templateId 字典序。保证两端稳定一致。
- 同 id 去重（id 已含 templateId+窗起始，天然唯一）。

## 6. 取整与格式化（双端必须一致）
- 小时：分钟/60，保留 1 位小数，四舍五入（half-up）。中位数若偶数个取中间两数均值后同样规则。
- 百分比阈值用乘法比较（`x < M*0.85`），不预先取整，避免双端取整漂移。
- 数字占位直接转字符串，不带千分位。

## 7. 合规自检（R6 禁词扫描，随测试跑）
对所有模板渲染输出跑禁词表扫描（见 INSIGHT_TEMPLATES.md §禁词），命中「因为/所以/导致/引发/说明你/造成/使得/因此」等即测试失败。

## 8. 对拍测试（R9）
两端读 `docs/fixtures/records_sample.json`，调用 InsightEngine，断言输出的 `[InsightCard]` 逐字段（id/templateId/category/window/involvedTypes/params 排序后）完全一致。新增一个 fixture `docs/fixtures/insight_expected.json` 作为期望输出，双端都对它断言。
