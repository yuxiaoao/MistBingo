# 更新日志

## 1.2.0

### 新增

- 每人每日限购
  - `/mistshop limit <分类> <序号> <次数>`
  - `0` 表示取消限购
  - 每个玩家单独计数，按 `config.yml` 的 `refresh.zone` 每天 0 点重置
  - 限购记录保存在 `plugins/MistBingo/shop-limits.yml`
  - GUI Lore 显示“今日限购：已买/上限”，买完显示“今日已售罄”
- 上架商品时直接选择支付方式
  - `/mistshop add voucher <价格> [分类]`
  - `/mistshop add item <材料> <数量> [分类]`
- `/mistshop payment <分类> <序号> voucher|item ...` 修改已有商品支付方式

### 修复

- 修复物品支付扣款后被误判为“扣款异常”并退款的问题
- 修复 `defaultMenu()` 取第一个分类而不是 `default` 分类的问题
- 修复空默认分类启动时自动生成 51 件目录、覆盖已有分类的问题
- 保存 `shops.yml` 时输出成功/失败日志，便于排查文件占用
- 启动和重载时输出真实的 `config.yml`、`shops.yml` 路径

### 汉化

- 补充海带、海带植株、仙人掌、仙人掌花、棕色蘑菇、红色蘑菇、海泡菜
- 补充西瓜、南瓜、西瓜茎、南瓜茎、雕刻南瓜、南瓜灯等

## 1.1.9

- 物品支付改用 `Inventory.removeItem` 实际扣除
- 按“实际扣除数量”判断成功，不再扣完重新数背包
- 扣除失败时只退实际扣掉的部分

## 1.1.8

- `/mistshop add` 支持分类在前的写法：`/mistshop add <分类> <价格>`
- 修复 `/mistshop add 2` 后 Tab 补全错误出现 `item` / `voucher`
- 新增 `/mistshop payment`

## 1.1.4

- 商店改为“主菜单 → 分类页”结构
- 分类支持 `title`、`icon`、`slot`、`open`
- 商品支持固定槽位 `slot`（9-44）
- 潜影盒商品支持 `fill`，自动填满 27 格
- 商品支持 `amount` 总数量，例如一整盒木头 1728 个
- 商品支持 `cost-items` 物品兑换
- 支持 CraftEngine 自定义物品

## 1.0.4

- 完成集物表获得兑换券
- 右键兑换券打开商店
- 默认建材目录
- GUI 商店与拖拽保护

## 1.0.1

- 修复兑换券发放和集物表刷新问题

## 1.0.0

- 首个版本：每日 3×3 集物表、提交物品、完成奖励
