# 核心模块隐式不变量清单

状态:TESTED = 属性测试覆盖 | GATE = 构建门禁覆盖 | UNKNOWN = 无法证明亦无法反驳(附卡点)

| # | 不变量(形式化陈述) | 状态 | 证据/卡点 |
|---|---|---|---|
| I1 | ∀x∈AppSettings: decode(encode(x)) = x(序列化往返恒等) | TESTED | SettingsPropertiesTest.p1,200 个生成器实例 |
| I2 | ∀s∈String: decode(s) 不抛异常(损坏→默认值+备份) | TESTED | p2,含 JSON 注入/10 万字符/超版本号语料 |
| I3 | ∀x: migratedChrome²(x)=migratedChrome(x)(迁移幂等) | TESTED | p3;另有既有 MigratedChromeTest |
| I4 | ∀v: isNewer(v,v)=false 且 isNewer 对垃圾输入全函数 | TESTED | p4/p5(R36/37 版本事故来源) |
| I5 | ∀t: urls(t)⊆https 协议 URL(入口无明文) | TESTED | p6(R39 https-only 来源) |
| I6 | OpLog 环形缓冲: ∀n>300 次写入, snapshot().size≤300 ∧ 尾部=最新 | TESTED | p7 |
| I7 | styleSlot 对全枚举域 GlassMode×UiStyle 全函数且确定 | TESTED | p8(三主题分槽架构来源) |
| I8 | updateExtras 序列 = 逐字段合并(无陈旧快照复活) | TESTED | p9(R46 开关自动回弹来源);GATE:静态断言禁止 setExtras(extras.copy( |
| I9 | 壁纸历史 trim 后 ≤ MAX_HISTORY 且 keep 集合豁免 | UNKNOWN | 卡点:trim 为 private 且需真实位图解码管线(ImageDecoder 在 Robolectric 受限);隔离需放宽可见性=改代码,违反"禁止顺手重构" |
| I10 | 锁定态: |offsetX| ≤ 0.22·ballPx ∀拖动输入 | UNKNOWN | 卡点:offsetX 为组件内部状态,外部不可观测;可观测化需测试钩子=改公开面,违反硬约束 |
| I11 | 设置防抖写盘:静默窗后 storage=最后编码值 | TESTED(既有) | SettingsRepositoryTest(74 测试册内) |
| I12 | kit 公共 API 签名稳定 | GATE | api dump/check(100 类 diff 空) |
| I13 | 三语字符串 parity + token 边界 | GATE | StringResourcesTest + tokens check |
