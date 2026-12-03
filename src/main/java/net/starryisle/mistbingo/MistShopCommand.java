package net.starryisle.mistbingo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** {@code /mistshop [分类|create|list|add|additem|remove|open|close|reload]}. */
public final class MistShopCommand implements CommandExecutor, TabCompleter {

    private final MistBingoPlugin plugin;

    public MistShopCommand(MistBingoPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("这个命令只能玩家使用");
            return true;
        }

        if (args.length == 0) {
            if (!player.hasPermission("mistbingo.shop")) {
                player.sendMessage("§c没有权限");
                return true;
            }
            plugin.shop().open(player);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "reload" -> {
                if (!admin(player)) {
                    return true;
                }
                plugin.reloadPluginConfig();
                player.sendMessage("§aMistBingo 配置已重载。");
            }
            case "create" -> {
                if (!admin(player)) {
                    return true;
                }
                if (args.length < 4) {
                    player.sendMessage("§c用法: /mistshop create <ID> <图标材料> <标题>");
                    return true;
                }
                String id = args[1].toLowerCase(Locale.ROOT);
                if (!id.matches("[a-z0-9_-]{1,24}")) {
                    player.sendMessage("§cID 只能用小写字母、数字、_ 或 -，最长 24 位");
                    return true;
                }
                Material icon = Material.matchMaterial(args[2]);
                if (icon == null || icon.isAir()) {
                    player.sendMessage("§c未知材料: " + args[2]);
                    return true;
                }
                String title = String.join(" ", java.util.Arrays.copyOfRange(args, 3, args.length));
                ShopMenu created = plugin.shop().createMenu(id, title, icon);
                if (created == null) {
                    player.sendMessage("§c分类已存在: " + id);
                    return true;
                }
                player.sendMessage("§a已创建分类 §f" + id + " §7标题 §f" + title
                        + " §7图标 §f" + icon.name());
            }
            case "delete" -> {
                if (!admin(player)) {
                    return true;
                }
                if (args.length < 2) {
                    player.sendMessage("§c用法: /mistshop delete <ID>");
                    return true;
                }
                if (!plugin.shop().deleteMenu(args[1])) {
                    player.sendMessage("§c删除失败：分类不存在，或这是最后一个分类");
                    return true;
                }
                player.sendMessage("§a已删除分类: " + args[1]);
            }
            case "add" -> {
                if (!admin(player)) {
                    return true;
                }
                if (args.length < 2) {
                    player.sendMessage("§c用法: /mistshop add <价格> [分类]");
                    player.sendMessage("§c  或: /mistshop add voucher <价格> [分类]");
                    player.sendMessage("§c  或: /mistshop add item <材料> <数量> [分类]");
                    return true;
                }
                String first = args[1].toLowerCase(Locale.ROOT);
                if (first.equals("voucher") || first.equals("券")) {
                    if (args.length < 3) {
                        player.sendMessage("§c用法: /mistshop add voucher <价格> [分类]");
                        return true;
                    }
                    addVoucher(player, args[2], args.length >= 4 ? args[3] : null);
                    return true;
                }
                if (first.equals("item") || first.equals("物品")) {
                    if (args.length < 5) {
                        player.sendMessage("§c用法: /mistshop add item <材料> <数量> [分类]");
                        return true;
                    }
                    addItem(player, args[2], args[3], args.length >= 5 ? args[4] : null);
                    return true;
                }
                String priceArg = args[1];
                String menuArg = args.length >= 3 ? args[2] : null;
                if (menuArg != null
                        && plugin.shop().menu(priceArg) != null
                        && parseIntOrNull(menuArg) != null) {
                    // Also accept the menu-first form: /mistshop add default 2
                    menuArg = priceArg;
                    priceArg = args[2];
                }
                addVoucher(player, priceArg, menuArg);
            }
            case "additem" -> {
                if (!admin(player)) {
                    return true;
                }
                if (args.length < 3) {
                    player.sendMessage("§c用法: /mistshop additem <材料> <数量> [分类] 或 <分类> <材料> <数量>");
                    return true;
                }
                String materialArg = args[1];
                String amountArg = args[2];
                String menuArg = args.length >= 4 ? args[3] : null;
                if (menuArg != null
                        && plugin.shop().menu(materialArg) != null
                        && Material.matchMaterial(amountArg) != null) {
                    // Also accept the menu-first form.
                    menuArg = materialArg;
                    materialArg = args[2];
                    amountArg = args[3];
                }
                Material material = Material.matchMaterial(materialArg);
                if (material == null || material.isAir()) {
                    player.sendMessage("§c未知材料: " + materialArg);
                    return true;
                }
                Integer parsedAmount = parseIntOrNull(amountArg);
                if (parsedAmount == null) {
                    player.sendMessage("§c数量必须是数字");
                    return true;
                }
                int amount = parsedAmount;
                if (amount <= 0) {
                    player.sendMessage("§c数量必须大于 0");
                    return true;
                }
                if (amount > ShopService.MAX_PRICE) {
                    player.sendMessage("§c数量不能超过 " + ShopService.MAX_PRICE);
                    return true;
                }
                ShopMenu menu = menuArg != null ? plugin.shop().menu(menuArg)
                        : plugin.shop().defaultMenu();
                if (menu == null) {
                    player.sendMessage("§c找不到分类: " + menuArg);
                    return true;
                }
                ItemStack hand = player.getInventory().getItemInMainHand();
                if (hand.getType().isAir() || hand.getAmount() <= 0) {
                    player.sendMessage("§c手上没有物品");
                    return true;
                }
                plugin.shop().add(menu.id(), new ShopEntry(hand.clone(), 0,
                        List.of(new ItemCost(material, amount))));
                player.sendMessage("§a已上架到 §f" + menu.id() + " §7：§f" + hand.getType()
                        + " ×" + hand.getAmount() + " §7需要 §e"
                        + plugin.names().of(material) + " ×" + amount);
            }
            case "generate", "build" -> {
                if (!admin(player)) {
                    return true;
                }
                int price = plugin.getConfig().getInt("shop.catalog-price", 1);
                if (args.length >= 2) {
                    try {
                        price = Integer.parseInt(args[1]);
                    } catch (NumberFormatException exception) {
                        player.sendMessage("§c价格必须是数字");
                        return true;
                    }
                }
                if (price <= 0) {
                    player.sendMessage("§c价格必须大于 0");
                    return true;
                }
                if (price > ShopService.MAX_PRICE) {
                    player.sendMessage("§c价格不能超过 " + ShopService.MAX_PRICE);
                    return true;
                }
                ShopMenu menu = args.length >= 3 ? plugin.shop().menu(args[2])
                        : plugin.shop().defaultMenu();
                if (menu == null) {
                    player.sendMessage("§c找不到分类: " + args[2]);
                    return true;
                }
                List<ShopEntry> catalog = new ShopCatalog(plugin).build(price);
                plugin.shop().replace(menu.id(), catalog);
                player.sendMessage("§a已生成 §f" + menu.id() + " §a目录：§f" + catalog.size()
                        + " §a件，单价 §e" + price + " §a券");
            }
            case "edit" -> {
                player.sendMessage("§7上架指令：");
                player.sendMessage("§f  手持物品执行 §e/mistshop add <价格> [分类] §7（兑换券）");
                player.sendMessage("§f  手持物品执行 §e/mistshop additem <材料> <数量> [分类] §7（物品兑换）");
                player.sendMessage("§f  §e/mistshop list [分类] §7查看，§e/mistshop remove <序号> [分类] §7下架");
                player.sendMessage("§f  §e/mistshop slot <分类> <槽位> §7调整主菜单位置");
                player.sendMessage("§f  §e/mistshop itemslot <分类> <序号> <槽位> §7调整商品位置");
            }
            case "slot" -> {
                if (!admin(player)) {
                    return true;
                }
                if (args.length < 3) {
                    player.sendMessage("§c用法: /mistshop slot <分类> <槽位> （0-53，-1 为自动）");
                    return true;
                }
                ShopMenu menu = plugin.shop().menu(args[1]);
                if (menu == null) {
                    player.sendMessage("§c找不到分类: " + args[1]);
                    return true;
                }
                int slot;
                try {
                    slot = Integer.parseInt(args[2]);
                } catch (NumberFormatException exception) {
                    player.sendMessage("§c槽位必须是数字");
                    return true;
                }
                if (slot < -1 || slot > 53 || slot == 4 || slot == 49) {
                    player.sendMessage("§c槽位范围 0-53；4 和 49 是余额/关闭按钮，不能用");
                    return true;
                }
                menu.slot(slot);
                plugin.shop().save();
                player.sendMessage(slot < 0
                        ? "§a分类 §f" + menu.id() + " §a已改为自动排列"
                        : "§a分类 §f" + menu.id() + " §a已固定到槽位 §e" + slot);
            }
            case "itemslot" -> {
                if (!admin(player)) {
                    return true;
                }
                if (args.length < 4) {
                    player.sendMessage("§c用法: /mistshop itemslot <分类> <商品序号> <槽位> （9-44，-1 为自动）");
                    return true;
                }
                ShopMenu menu = plugin.shop().menu(args[1]);
                if (menu == null) {
                    player.sendMessage("§c找不到分类: " + args[1]);
                    return true;
                }
                int index;
                int slot;
                try {
                    index = Integer.parseInt(args[2]);
                    slot = Integer.parseInt(args[3]);
                } catch (NumberFormatException exception) {
                    player.sendMessage("§c商品序号和槽位必须是数字");
                    return true;
                }
                if (slot < -1 || slot > 44 || (slot >= 0 && slot < 9)) {
                    player.sendMessage("§c槽位范围是 9-44；-1 为自动");
                    return true;
                }
                ShopEntry updated = plugin.shop().setSlot(menu.id(), index, slot);
                if (updated == null) {
                    player.sendMessage("§c商品序号超出范围");
                    return true;
                }
                player.sendMessage(slot < 0
                        ? "§a商品 §f#" + index + " §a已改为自动排列"
                        : "§a商品 §f#" + index + " §a已固定到槽位 §e" + slot);
            }
            case "payment" -> {
                if (!admin(player)) {
                    return true;
                }
                if (args.length < 5) {
                    player.sendMessage("§c用法: /mistshop payment <分类> <序号> voucher <价格>");
                    player.sendMessage("§c  或: /mistshop payment <分类> <序号> item <材料> <数量>");
                    return true;
                }
                ShopMenu menu = plugin.shop().menu(args[1]);
                if (menu == null) {
                    player.sendMessage("§c找不到分类: " + args[1]);
                    return true;
                }
                Integer index = parseIntOrNull(args[2]);
                if (index == null) {
                    player.sendMessage("§c商品序号必须是数字");
                    return true;
                }
                String mode = args[3].toLowerCase(Locale.ROOT);
                int price = 0;
                List<ItemCost> costs = List.of();
                if (mode.equals("voucher") || mode.equals("券")) {
                    Integer value = parseIntOrNull(args[4]);
                    if (value == null || value <= 0 || value > ShopService.MAX_PRICE) {
                        player.sendMessage("§c价格必须是 1-" + ShopService.MAX_PRICE + " 的数字");
                        return true;
                    }
                    price = value;
                } else if (mode.equals("item") || mode.equals("物品")) {
                    if (args.length < 6) {
                        player.sendMessage("§c用法: /mistshop payment <分类> <序号> item <材料> <数量>");
                        return true;
                    }
                    Material material = Material.matchMaterial(args[4]);
                    if (material == null || material.isAir()) {
                        player.sendMessage("§c未知材料: " + args[4]);
                        return true;
                    }
                    Integer amount = parseIntOrNull(args[5]);
                    if (amount == null || amount <= 0 || amount > ShopService.MAX_PRICE) {
                        player.sendMessage("§c数量必须是 1-" + ShopService.MAX_PRICE + " 的数字");
                        return true;
                    }
                    costs = List.of(new ItemCost(material, amount));
                } else {
                    player.sendMessage("§c支付方式只能是 voucher 或 item");
                    return true;
                }
                ShopEntry updated = plugin.shop().setPayment(menu.id(), index, price, costs);
                if (updated == null) {
                    player.sendMessage("§c商品序号超出范围");
                    return true;
                }
                player.sendMessage(mode.startsWith("v") || mode.equals("券")
                        ? "§a商品 §f#" + index + " §a已改为 §e" + price + " 张兑换券"
                        : "§a商品 §f#" + index + " §a已改为物品支付: §e"
                                + plugin.names().of(costs.get(0).material()) + " ×" + costs.get(0).amount());
            }
            case "limit" -> {
                if (!admin(player)) {
                    return true;
                }
                if (args.length < 4) {
                    player.sendMessage("§c用法: /mistshop limit <分类> <序号> <次数>（0 = 不限购）");
                    return true;
                }
                ShopMenu menu = plugin.shop().menu(args[1]);
                if (menu == null) {
                    player.sendMessage("§c找不到分类: " + args[1]);
                    return true;
                }
                Integer index = parseIntOrNull(args[2]);
                Integer limit = parseIntOrNull(args[3]);
                if (index == null || limit == null) {
                    player.sendMessage("§c序号和次数必须是数字");
                    return true;
                }
                ShopEntry updated = plugin.shop().setLimit(menu.id(), index, limit);
                if (updated == null) {
                    player.sendMessage("§c商品序号超出范围");
                    return true;
                }
                player.sendMessage(updated.hasLimit()
                        ? "§a商品 §f#" + index + " §a已设置每日限购 §e" + updated.limit() + " §a次"
                        : "§a商品 §f#" + index + " §a已取消限购");
            }
            case "list" -> {
                if (!admin(player)) {
                    return true;
                }
                if (args.length == 1) {
                    List<ShopMenu> menus = new ArrayList<>(plugin.shop().menuList());
                    player.sendMessage("§6商店分类（" + menus.size() + "）：");
                    for (ShopMenu menu : menus) {
                        player.sendMessage("§7- §f" + menu.id() + " §7" + menu.title()
                                + " §7商品 §f" + menu.offerCount()
                                + " §7槽位 §f" + (menu.slot() < 0 ? "自动" : menu.slot())
                                + (menu.open() ? " §a开启" : " §c关闭"));
                    }
                    return true;
                }
                ShopMenu menu = plugin.shop().menu(args[1]);
                if (menu == null) {
                    player.sendMessage("§c找不到分类: " + args[1]);
                    return true;
                }
                List<ShopEntry> offers = menu.offers();
                if (offers.isEmpty()) {
                    player.sendMessage("§7这个分类还没有商品");
                    return true;
                }
                player.sendMessage("§6" + menu.id() + " 商品（" + offers.size() + "）：");
                for (int index = 0; index < offers.size(); index++) {
                    ShopEntry entry = offers.get(index);
                    StringBuilder costs = new StringBuilder();
                    if (entry.price() > 0) {
                        costs.append("价格 ").append(entry.price()).append(" 券");
                    }
                    for (ItemCost cost : entry.itemCosts()) {
                        if (costs.length() > 0) {
                            costs.append(" + ");
                        }
                        costs.append(plugin.names().of(cost.material()))
                                .append(" ×").append(cost.amount());
                    }
                    player.sendMessage("§7#" + index + " §f" + entry.item().getType()
                            + " ×" + entry.quantity() + " §7需要 §e" + costs
                            + (entry.hasLimit() ? " §7限购 §e" + entry.limit() + "§7/天" : "")
                            + " §7槽位 §f" + (entry.hasFixedSlot() ? entry.slot() : "自动"));
                }
            }
            case "remove" -> {
                if (!admin(player)) {
                    return true;
                }
                if (args.length < 2) {
                    player.sendMessage("§c用法: /mistshop remove <序号> [分类]");
                    return true;
                }
                ShopMenu menu = args.length >= 3 ? plugin.shop().menu(args[2])
                        : plugin.shop().defaultMenu();
                if (menu == null) {
                    player.sendMessage("§c找不到分类: " + args[2]);
                    return true;
                }
                try {
                    int index = Integer.parseInt(args[1]);
                    ShopEntry removed = plugin.shop().remove(menu.id(), index);
                    if (removed == null) {
                        player.sendMessage("§c序号超出范围");
                        return true;
                    }
                    player.sendMessage("§a已下架 §f" + removed.item().getType());
                } catch (NumberFormatException exception) {
                    player.sendMessage("§c序号必须是数字");
                }
            }
            case "open", "close" -> {
                if (!admin(player)) {
                    return true;
                }
                ShopMenu menu = args.length >= 2 ? plugin.shop().menu(args[1])
                        : plugin.shop().defaultMenu();
                if (menu == null) {
                    player.sendMessage("§c找不到分类: "
                            + (args.length >= 2 ? args[1] : "default"));
                    return true;
                }
                boolean want = sub.equals("open");
                if (menu.open() != want) {
                    plugin.shop().toggle(menu.id());
                }
                player.sendMessage(want ? "§a分类已开启: " + menu.id()
                        : "§c分类已关闭: " + menu.id());
            }
            default -> {
                ShopMenu menu = plugin.shop().menu(args[0]);
                if (menu != null) {
                    if (!player.hasPermission("mistbingo.shop")) {
                        player.sendMessage("§c没有权限");
                        return true;
                    }
                    plugin.shop().open(player, menu.id());
                    return true;
                }
                player.sendMessage("§c用法: /mistshop [分类] | create | list | add | additem | remove | open | close | reload");
            }
        }
        return true;
    }

    private void addVoucher(Player player, String priceArg, String menuArg) {
        Integer parsedPrice = parseIntOrNull(priceArg);
        if (parsedPrice == null) {
            player.sendMessage("§c价格必须是数字");
            return;
        }
        int price = parsedPrice;
        if (price <= 0) {
            player.sendMessage("§c价格必须大于 0");
            return;
        }
        if (price > ShopService.MAX_PRICE) {
            player.sendMessage("§c价格不能超过 " + ShopService.MAX_PRICE);
            return;
        }
        ShopMenu menu = menuArg != null ? plugin.shop().menu(menuArg)
                : plugin.shop().defaultMenu();
        if (menu == null) {
            player.sendMessage("§c找不到分类: " + menuArg);
            return;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType().isAir() || hand.getAmount() <= 0) {
            player.sendMessage("§c手上没有物品");
            return;
        }
        plugin.shop().add(menu.id(), new ShopEntry(hand.clone(), price));
        player.sendMessage("§a已上架到 §f" + menu.id() + " §7：§f" + hand.getType()
                + " ×" + hand.getAmount() + " §7价格 §e" + price + " §7张券");
    }

    private void addItem(Player player, String materialArg, String amountArg, String menuArg) {
        Material material = Material.matchMaterial(materialArg);
        if (material == null || material.isAir()) {
            player.sendMessage("§c未知材料: " + materialArg);
            return;
        }
        Integer parsedAmount = parseIntOrNull(amountArg);
        if (parsedAmount == null) {
            player.sendMessage("§c数量必须是数字");
            return;
        }
        int amount = parsedAmount;
        if (amount <= 0) {
            player.sendMessage("§c数量必须大于 0");
            return;
        }
        if (amount > ShopService.MAX_PRICE) {
            player.sendMessage("§c数量不能超过 " + ShopService.MAX_PRICE);
            return;
        }
        ShopMenu menu = menuArg != null ? plugin.shop().menu(menuArg)
                : plugin.shop().defaultMenu();
        if (menu == null) {
            player.sendMessage("§c找不到分类: " + menuArg);
            return;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType().isAir() || hand.getAmount() <= 0) {
            player.sendMessage("§c手上没有物品");
            return;
        }
        plugin.shop().add(menu.id(), new ShopEntry(hand.clone(), 0,
                List.of(new ItemCost(material, amount))));
        player.sendMessage("§a已上架到 §f" + menu.id() + " §7：§f" + hand.getType()
                + " ×" + hand.getAmount() + " §7需要 §e"
                + plugin.names().of(material) + " ×" + amount);
    }

    private boolean admin(Player player) {
        if (!plugin.isAdmin(player)) {
            player.sendMessage("§c需要管理权限");
            return false;
        }
        return true;
    }

    private static Integer parseIntOrNull(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> suggestions = new ArrayList<>();
        if (!(sender instanceof Player player)) {
            return suggestions;
        }
        if (args.length == 1) {
            if (plugin.isAdmin(player)) {
                for (String option : new String[]{"create", "delete", "slot", "itemslot", "payment", "limit", "list",
                        "remove", "add", "additem", "open", "close", "generate", "reload"}) {
                    if (option.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                        suggestions.add(option);
                    }
                }
            }
            for (ShopMenu menu : plugin.shop().menuList()) {
                if (menu.id().startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    suggestions.add(menu.id());
                }
            }
            return suggestions;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            if (sub.equals("additem")) {
                String prefix = args[1].toUpperCase(Locale.ROOT);
                for (Material material : Material.values()) {
                    if (material.isAir() || material.name().startsWith("LEGACY_")) {
                        continue;
                    }
                    if (material.name().startsWith(prefix)) {
                        suggestions.add(material.name());
                        if (suggestions.size() >= 30) {
                            break;
                        }
                    }
                }
            } else if (sub.equals("add")) {
                if (parseIntOrNull(args[1]) == null) {
                    for (String mode : new String[]{"voucher", "item"}) {
                        if (mode.startsWith(args[1].toLowerCase(Locale.ROOT))) {
                            suggestions.add(mode);
                        }
                    }
                }
                for (ShopMenu menu : plugin.shop().menuList()) {
                    if (menu.id().startsWith(args[1].toLowerCase(Locale.ROOT))) {
                        suggestions.add(menu.id());
                    }
                }
            } else if (sub.equals("list") || sub.equals("slot") || sub.equals("payment")
                    || sub.equals("limit") || sub.equals("remove") || sub.equals("open")
                    || sub.equals("close") || sub.equals("generate")) {
                for (ShopMenu menu : plugin.shop().menuList()) {
                    if (menu.id().startsWith(args[1].toLowerCase(Locale.ROOT))) {
                        suggestions.add(menu.id());
                    }
                }
            }
        } else if (args.length == 3 && sub.equals("additem")) {
            for (ShopMenu menu : plugin.shop().menuList()) {
                if (menu.id().startsWith(args[2].toLowerCase(Locale.ROOT))) {
                    suggestions.add(menu.id());
                }
            }
        } else if (args.length == 3 && sub.equals("add")
                && parseIntOrNull(args[1]) != null) {
            for (ShopMenu menu : plugin.shop().menuList()) {
                if (menu.id().startsWith(args[2].toLowerCase(Locale.ROOT))) {
                    suggestions.add(menu.id());
                }
            }
        } else if (args.length == 3 && sub.equals("add")
                && args[1].equalsIgnoreCase("item")) {
            String prefix = args[2].toUpperCase(Locale.ROOT);
            for (Material material : Material.values()) {
                if (material.isAir() || material.name().startsWith("LEGACY_")) {
                    continue;
                }
                if (material.name().startsWith(prefix)) {
                    suggestions.add(material.name());
                    if (suggestions.size() >= 30) {
                        break;
                    }
                }
            }
        } else if (args.length == 4 && sub.equals("add")
                && args[1].equalsIgnoreCase("voucher")) {
            for (ShopMenu menu : plugin.shop().menuList()) {
                if (menu.id().startsWith(args[3].toLowerCase(Locale.ROOT))) {
                    suggestions.add(menu.id());
                }
            }
        } else if (args.length == 5 && sub.equals("add")
                && args[1].equalsIgnoreCase("item")) {
            for (ShopMenu menu : plugin.shop().menuList()) {
                if (menu.id().startsWith(args[4].toLowerCase(Locale.ROOT))) {
                    suggestions.add(menu.id());
                }
            }
        } else if (args.length == 4 && sub.equals("payment")) {
            for (String mode : new String[]{"voucher", "item"}) {
                if (mode.startsWith(args[3].toLowerCase(Locale.ROOT))) {
                    suggestions.add(mode);
                }
            }
        } else if (args.length == 5 && sub.equals("payment")
                && args[3].equalsIgnoreCase("item")) {
            String prefix = args[4].toUpperCase(Locale.ROOT);
            for (Material material : Material.values()) {
                if (material.isAir() || material.name().startsWith("LEGACY_")) {
                    continue;
                }
                if (material.name().startsWith(prefix)) {
                    suggestions.add(material.name());
                    if (suggestions.size() >= 30) {
                        break;
                    }
                }
            }
        }
        return suggestions;
    }
}
