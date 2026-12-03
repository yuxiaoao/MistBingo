# MistBingo 使用说明

## 安装

1. 把 `MistBingo-x.y.z.jar` 放进服务器的 `plugins/` 目录
2. 重启服务器
3. 首次启动生成：

```text
plugins/MistBingo/config.yml
plugins/MistBingo/data.yml
plugins/MistBingo/shops.yml
plugins/MistBingo/shop-limits.yml
```

要求：

- Paper/Spigot 1.20+
- Java 21+

## 玩家命令

```text
/mistdaily                  查看今天的集物表
/mistdaily submit           提交背包里能提交的物品
/mistdaily pending          查看未完成集物表数量
/mistshop                   打开商店分类菜单
/mistshop <分类>            直接打开某个分类
```

完成一行、一列或对角线会获得兑换券。右键兑换券也可以打开商店。

## 管理员命令

```text
/mistshop create <ID> <图标> <标题>       创建分类
/mistshop delete <ID>                     删除分类
/mistshop slot <分类> <0-53|-1>           分类按钮在主菜单的槽位
/mistshop itemslot <分类> <序号> <9-44|-1> 商品在商品页的槽位
/mistshop add voucher <价格> [分类]       手持物品上架，兑换券支付
/mistshop add item <材料> <数量> [分类]   手持物品上架，物品支付
/mistshop add <价格> [分类]               兑换券支付的简写
/mistshop add <分类> <价格>               也支持分类在前
/mistshop payment <分类> <序号> voucher <价格>
/mistshop payment <分类> <序号> item <材料> <数量>
/mistshop limit <分类> <序号> <次数>      每日每人限购，0 = 无限
/mistshop list [分类]                     列出分类或商品
/mistshop remove <序号> [分类]            下架商品
/mistshop open|close [分类]               开关分类
/mistshop generate <价格> [分类]          重新生成默认建材目录
/mistshop reload                          重载 config.yml 和 shops.yml
```

权限：

```text
mistbingo.use     使用 /mistdaily
mistbingo.shop    打开商店
mistbingo.admin   管理命令
```

## 商店结构

`shops.yml`：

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
        slot: 9
        limit: 3
```

字段：

| 字段 | 说明 |
|---|---|
| `title` | 分类标题 |
| `icon` | 主菜单图标 Material |
| `slot` | 分类按钮槽位 0-53，-1 自动 |
| `open` | 分类是否开放 |
| `offers` | 商品列表 |
| `item` | 商品物品，可写 Material 名或 base64 |
| `price` | 兑换券价格，0 表示不收券 |
| `cost-items` | 物品成本列表 |
| `fill` | 潜影盒填充：`material` + `amount` |
| `amount` | 总发放数量，例如 1728 |
| `slot` | 商品槽位 9-44，-1 自动 |
| `limit` | 每人每日限购次数，省略或 0 表示无限 |

### 物品支付

```yaml
      '1':
        item: CARROT
        amount: 64
        price: 0
        cost-items:
          - material: DIAMOND
            amount: 10
```

### 潜影盒整盒木头

```yaml
      '2':
        item: SHULKER_BOX
        fill:
          material: OAK_LOG
          amount: 64
        price: 2
```

`fill` 会填满 27 格，每格 64 个。

### 散装一整盒数量

```yaml
      '3':
        item: OAK_LOG
        amount: 1728
        price: 2
```

`1728 = 27 × 64`，购买后自动拆成 27 组发放。

### 限购

```yaml
      '4':
        item: DIAMOND
        amount: 1
        price: 2
        limit: 3
```

表示每人每天最多买 3 次。

## 重载与保存

```text
/mistshop reload
```

会重新读取 `config.yml` 和 `shops.yml`，但：

- 已经打开的商店 GUI 必须关闭重开
- 旧根目录 `offers:` 只会在内存迁移，文件不会自动改写成 `menus:`
- 执行一次 `/mistshop slot default 11` 或任意上架/下架操作才会重写文件
- 换 jar 后必须重启服务器，reload 不会重新加载代码

保存时会输出：

```text
[MistBingo] shops.yml 已保存: ...\shops.yml (xxxx 字节)
```

失败会输出完整异常。

## 常见问题

### 改了配置没生效

看启动日志：

```text
[MistBingo] 配置文件: ...
[MistBingo] 商店文件: ...
```

确认你编辑的是日志里的路径，不是 `plugins/DailyBingo` 或本地副本。

### 商店文件一直是旧格式 `offers:`

重启和 reload 不会重写旧格式；执行一次保存操作：

```text
/mistshop slot default 11
```

### 显示英文物品名

中文名来自 jar 内的 `item-names-zh_cn.properties`，没有对应键的 Material 会显示英文。把英文名反馈给维护者补充。

### 扣款异常

升级到 1.1.9 以上。

### PlugMan 热加载报 `ConcurrentModificationException`

不要在运行中用 PlugMan 热加载 MistBingo，完整重启服务器。

## 数据文件

```text
data.yml           玩家集物进度
shops.yml          分类与商品
shop-limits.yml    每日限购计数
config.yml         主配置
```

## 更新日志

见 [CHANGELOG.md](CHANGELOG.md)。
