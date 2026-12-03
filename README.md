# MistBingo

每日 3×3 集物（Bingo）+ 建材兑换券商店，Paper/Spigot 插件。

- 玩家每天获得一张 3×3 集物表，提交物品凑成任意一行、一列或对角线即可完成
- 完成获得建材兑换券，右键打开商店兑换建材
- 支持聊天栏可点击卡片、GUI 商店、每日刷新、未完成卡片累积
- 可选完成奖励：通过控制台命令发放金币（默认 `money give %player% 400`）

- [使用说明](USAGE.md)
- [更新日志](CHANGELOG.md)

## 环境

- Paper/Spigot 1.20+
- Java 21+（编译目标 21）
- 无第三方运行时依赖

## 构建

```bash
mvn package
```

产物：`target/MistBingo-1.2.0.jar`

## 安装

1. 把 jar 放进 `plugins/`
2. 重启服务器
3. 首次启动生成：
   - `plugins/MistBingo/config.yml`
   - `plugins/MistBingo/data.yml`
   - `plugins/MistBingo/shops.yml`

## 使用方法

### 玩家

```text
/mistdaily              查看今天的集物表
/mistdaily submit       提交背包里能提交的物品
/mistshop               打开商店分类菜单
/mistshop <分类>        直接进入某个分类
```

完成一行、一列或对角线会获得兑换券，右键兑换券也可以打开商店。

### 管理员上架商品

手持要出售的物品，执行：

```text
/mistshop add 2 建材
```

表示上架到“建材”分类，价格 2 张兑换券。

用物品兑换：

```text
/mistshop additem DIAMOND 10 建材
```

表示手持物品需要 10 个钻石兑换。

上架时也可以直接指定支付方式：

```text
/mistshop add voucher 2 建材
/mistshop add item DIAMOND 10 建材
```

已有商品改支付方式：

```text
/mistshop payment 建材 0 voucher 2
/mistshop payment 建材 0 item DIAMOND 10
```

限制每人每天最多兑换 3 次：

```text
/mistshop limit 建材 0 3
```

取消限购：

```text
/mistshop limit 建材 0 0
```

限购数据保存在 `plugins/MistBingo/shop-limits.yml`，按 `refresh.zone` 的每天 0 点重置。

### 建分类和调位置

```text
/mistshop create food APPLE 食物
/mistshop slot food 13
/mistshop itemslot 建材 0 13
```

- `create`：创建分类
- `slot`：分类按钮在主菜单的槽位（0-53）
- `itemslot`：商品在商品页的槽位（9-44）

### 整盒木头示例

一个装满 27 组橡木原木的潜影盒：

```yaml
menus:
  default:
    title: '&6建材'
    icon: BRICKS
    slot: 11
    open: true
    offers:
      '0':
        item: SHULKER_BOX
        fill:
          material: OAK_LOG
          amount: 64
        price: 2
```

`fill` 会把潜影盒的 27 格全部填成指定物品。

如果不想发潜影盒，而是直接发一整盒数量的散装木头：

```yaml
      '1':
        item: OAK_LOG
        amount: 1728
        price: 2
```

`amount: 1728` 等于 27 × 64，购买时会自动拆成 27 组发放。

### 重载

```text
/mistshop reload
```

只重载配置和商店；如果更新了插件 jar，仍然需要重启服务器。

## 玩家命令

```
/mistdaily                  查看今天的集物表
/mistdaily submit <序号>    提交指定卡片
/mistdaily pending          查看未完成卡片数量
```

聊天栏卡片支持鼠标悬停预览、点击提交。

## 管理员命令

```
/mistdaily reset                        重置自己的集物表与累计完成数
/mistdaily debug                        查看卡池、玩家状态、卡片进度
/mistdaily voucher [玩家] <数量>        发放兑换券（1–2304）

/mistshop                               打开商店分类菜单
/mistshop <分类>                        直接打开某个分类
/mistshop create <ID> <图标> <标题>      创建新分类
/mistshop delete <ID>                   删除分类
/mistshop slot <分类> <槽位>             调整分类按钮在主菜单的位置
/mistshop itemslot <分类> <序号> <槽位>  调整商品在商品页的位置
/mistshop add <价格> [分类]              手持物品上架（也支持 <分类> <价格>）
/mistshop add voucher <价格> [分类]      上架并选择兑换券支付
/mistshop add item <材料> <数量> [分类]   上架并选择物品支付
/mistshop additem <材料> <数量> [分类]   手持物品上架（也支持 <分类> <材料> <数量>）
/mistshop payment <分类> <序号> voucher <价格>   改成兑换券支付
/mistshop payment <分类> <序号> item <材料> <数量> 改成物品支付
/mistshop limit <分类> <序号> <次数>             设置每日每人限购（0 取消）
/mistshop list [分类]                   列出分类或商品
/mistshop remove <序号> [分类]           下架商品
/mistshop open|close [分类]              开关分类
/mistshop generate <价格> [分类]         重新生成默认建材目录
```

权限：

- `mistbingo.use`：使用 `/mistdaily`
- `mistbingo.shop`：打开商店
- `mistbingo.admin`：管理命令

## 配置要点

```yaml
refresh:
  hour: 0
  zone: Asia/Shanghai

max-pending: 7
data-retention-days: 90   # 0 = 不清理

# 完成一张表后执行的控制台命令
reward:
  commands:
    - 'money give %player% 400'

shop:
  style: gui              # gui 或 merchant
  catalog-on-start: true  # 仅在商店为空时生成默认目录
```

- 商店价格上限 2304；`merchant` 模式只支持 ≤64 的商品，且会跳过物品兑换商品
- `gui` 模式支持拖拽保护、点击购买和 300ms 防连点
- 商品分类保存在 `shops.yml` 的 `menus:` 下；旧的单层 `offers:` 会自动迁移成 `default` 分类
- 每个分类有 `title`、`icon`、`slot`、`open` 和独立的 `offers`
- `slot` 是主菜单槽位（0-53，-1 为自动排列；4 和 49 保留给余额/关闭按钮）
- 每个商品也可以写 `slot`（9-44，-1 为自动排列），只影响第一页固定位置；冲突时自动顺延
- 潜影盒商品可以用 `fill` 自动填满 27 格，例如 `material: OAK_LOG`、`amount: 64`
- 物品兑换商品在 `shops.yml` 里保存为 `cost-items`，例如 `material: DIAMOND`、`amount: 10`
- `item:` 也可以直接写材料名（如 `item: POTATO`），`amount:` 指定奖励数量，不用贴 base64
- 同一个商品可以同时设置兑换券价格和物品成本（手改配置即可）
- `data-retention-days` 控制长期不活跃玩家数据清理，设为 `0` 关闭

## 数据

- 玩家进度保存在 `data.yml`，写入使用临时文件 + 原子替换
- 商店商品保存在 `shops.yml`
- 清理逻辑按 `last-seen` 判断，启动时和每 6 小时运行一次
