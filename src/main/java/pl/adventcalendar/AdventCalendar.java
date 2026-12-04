package pl.adventcalendar;

import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.LocalDate;
import java.util.*;

public class AdventCalendar extends JavaPlugin implements Listener, CommandExecutor {
    private NamespacedKey npcKey;
    private final Map<UUID, String> claims = new HashMap<>();
    private final Map<UUID, Integer> editing = new HashMap<>();
    private static final int[] DEFAULT_SLOTS = {10,11,12,13,14,15,16,19,20,21,22,23,24,25,28,29,30,31,32,33,34,37,38,39};

    @Override public void onEnable() {
        saveDefaultConfig();
        npcKey = new NamespacedKey(this, "advent_calendar_npc");
        loadClaims();
        for (String cmd : List.of("kalendarz","edytujkalendarz","wybierzmiejscenakalendarza","usunietynpc")) {
            Objects.requireNonNull(getCommand(cmd)).setExecutor(this);
        }
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("AdventCalendar uruchomiony!");
    }

    @Override public void onDisable() { saveClaims(); }

    private void loadClaims() {
        if (!getDataFolder().exists()) getDataFolder().mkdirs();
        var file = new java.io.File(getDataFolder(), "claims.yml");
        if (!file.exists()) return;
        var cfg = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file);
        for (String id : cfg.getKeys(false)) {
            String value = cfg.getString(id);
            if (value != null) claims.put(UUID.fromString(id), value);
        }
    }
    private void saveClaims() {
        var cfg = new org.bukkit.configuration.file.YamlConfiguration();
        claims.forEach((id, value) -> cfg.set(id.toString(), value));
        try { cfg.save(new java.io.File(getDataFolder(), "claims.yml")); }
        catch (Exception ex) { getLogger().severe("Nie mozna zapisac claims.yml: " + ex.getMessage()); }
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Tej komendy moze uzyc tylko gracz."); return true; }
        String cmd = command.getName().toLowerCase(Locale.ROOT);
        if (cmd.equals("kalendarz")) { openCalendar(p, false); return true; }
        if (!p.hasPermission("adventcalendar.admin")) { p.sendMessage(color("&cNie masz uprawnien.")); return true; }
        if (cmd.equals("edytujkalendarz")) { editing.put(p.getUniqueId(), 1); openCalendar(p, true); return true; }
        if (cmd.equals("wybierzmiejscenakalendarza")) {
            removeNpc();
            ArmorStand stand = p.getWorld().spawn(p.getLocation(), ArmorStand.class, a -> {
                a.setCustomNameVisible(true);
                a.setCustomName(color(getConfig().getString("npc-name", "&c&lKALENDARZ ADWENTOWY")));
                a.setInvisible(true); a.setGravity(false); a.setInvulnerable(true);
                a.setCollidable(false); a.setBasePlate(false); a.setArms(false);
                a.getPersistentDataContainer().set(npcKey, PersistentDataType.BYTE, (byte)1);
            });
            getConfig().set("npc.uuid", stand.getUniqueId().toString());
            getConfig().set("npc.world", p.getWorld().getName());
            getConfig().set("npc.x", p.getLocation().getX());
            getConfig().set("npc.y", p.getLocation().getY());
            getConfig().set("npc.z", p.getLocation().getZ());
            getConfig().set("npc.yaw", p.getLocation().getYaw());
            getConfig().set("npc.pitch", p.getLocation().getPitch());
            saveConfig();
            p.sendMessage(color("&aNPC kalendarza ustawiony!"));
            return true;
        }
        if (cmd.equals("usunietynpc")) {
            removeNpc(); getConfig().set("npc", null); saveConfig();
            p.sendMessage(color("&aNPC kalendarza usuniety.")); return true;
        }
        return true;
    }

    private void removeNpc() {
        String id = getConfig().getString("npc.uuid");
        if (id == null) return;
        try {
            Entity e = Bukkit.getEntity(UUID.fromString(id));
            if (e != null) e.remove();
        } catch (IllegalArgumentException ignored) {}
    }

    private void openCalendar(Player p, boolean admin) {
        Inventory inv = Bukkit.createInventory(null, 54, color(getConfig().getString("title", "&8KALENDARZ ADWENTOWY")));
        ItemStack filler = item(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i=0;i<54;i++) inv.setItem(i, filler);
        int[] slots = getSlots();
        LocalDate now = LocalDate.now();
        for (int day=1; day<=24; day++) {
            int slot = slots[day-1];
            ConfigurationSection reward = getConfig().getConfigurationSection("rewards." + day);
            String name = reward == null ? "&6Prezent #" + day : reward.getString("name", "&6Prezent #" + day);
            Material mat = Material.BARREL;
            if (reward != null) {
                Material parsed = Material.matchMaterial(reward.getString("icon", "BARREL"));
                if (parsed != null) mat = parsed;
            }
            boolean claimed = isClaimed(p.getUniqueId(), day);
            boolean unlocked = now.getMonthValue() == 12 && now.getDayOfMonth() >= day;
            if (claimed) { mat = Material.LIME_STAINED_GLASS_PANE; name = "&aOdebrano - dzień " + day; }
            else if (!unlocked && !admin) { mat = Material.RED_STAINED_GLASS_PANE; name = "&cZablokowane - dzień " + day; }
            else if (admin) name = "&e[EDYCJA] &fDzień " + day + " &7(kliknij, aby ustawić nagrodę z ręki)";
            else name = name + " &7- kliknij, aby odebrać";
            ItemStack icon = item(mat, name);
            ItemMeta meta = icon.getItemMeta();
            meta.getPersistentDataContainer().set(new NamespacedKey(this, "day"), PersistentDataType.INTEGER, day);
            icon.setItemMeta(meta);
            inv.setItem(slot, icon);
        }
        p.openInventory(inv);
    }

    private int[] getSlots() {
        List<Integer> list = getConfig().getIntegerList("calendar-slots");
        if (list.size() != 24) return DEFAULT_SLOTS;
        int[] result = new int[24];
        for (int i=0;i<24;i++) result[i] = Math.max(0, Math.min(53, list.get(i)));
        return result;
    }

    private ItemStack item(Material mat, String name) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(color(name));
        stack.setItemMeta(meta);
        return stack;
    }
    private String color(String s) { return ChatColor.translateAlternateColorCodes('&', s == null ? "" : s); }
    private boolean isClaimed(UUID uuid, int day) {
        return claims.getOrDefault(uuid, "").contains("|" + LocalDate.now().getYear() + ":" + day + "|");
    }
    private void markClaimed(UUID uuid, int day) {
        String token = "|" + LocalDate.now().getYear() + ":" + day + "|";
        claims.put(uuid, claims.getOrDefault(uuid, "") + token);
        saveClaims();
    }

    @EventHandler public void onInventoryClick(org.bukkit.event.inventory.InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        String title = color(getConfig().getString("title", "&8KALENDARZ ADWENTOWY"));
        if (!e.getView().getTitle().equals(title)) return;
        e.setCancelled(true);
        if (e.getRawSlot() < 0 || e.getRawSlot() >= 54) return;
        int day = -1;
        int[] slots = getSlots();
        for (int i=0;i<24;i++) if (slots[i] == e.getRawSlot()) { day = i+1; break; }
        if (day < 1) return;
        if (p.hasPermission("adventcalendar.admin") && editing.containsKey(p.getUniqueId())) {
            ItemStack hand = p.getInventory().getItemInMainHand();
            if (hand.getType() == Material.AIR) { p.sendMessage(color("&cWez nagrode do reki i kliknij dzien.")); return; }
            getConfig().set("rewards." + day + ".icon", hand.getType().name());
            getConfig().set("rewards." + day + ".name", "&6Prezent #" + day);
            getConfig().set("rewards." + day + ".commands", Collections.emptyList());
            saveConfig();
            p.sendMessage(color("&aUstawiono ikone dnia " + day + ". Komendy nagrody ustaw w config.yml."));
            openCalendar(p, true);
            return;
        }
        LocalDate now = LocalDate.now();
        if (now.getMonthValue() != 12 || now.getDayOfMonth() < day) {
            p.sendMessage(color("&cTen prezent jest jeszcze zablokowany!")); return;
        }
        if (isClaimed(p.getUniqueId(), day)) {
            p.sendMessage(color("&eTen prezent zostal juz odebrany.")); return;
        }
        List<String> commands = getConfig().getStringList("rewards." + day + ".commands");
        for (String command : commands) Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command.replace("{player}", p.getName()));
        markClaimed(p.getUniqueId(), day);
        p.sendMessage(color("&aOdebrales prezent dnia " + day + "!"));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.3f);
        p.getWorld().spawnParticle(Particle.VILLAGER_HAPPY, p.getLocation().add(0,1,0), 18, .4,.5,.4, .05);
        openCalendar(p, false);
    }

    @EventHandler public void onInventoryClose(org.bukkit.event.inventory.InventoryCloseEvent e) {
        if (e.getPlayer() instanceof Player p &&
            e.getView().getTitle().equals(color(getConfig().getString("title", "&8KALENDARZ ADWENTOWY")))) {
            editing.remove(p.getUniqueId());
        }
    }

    @EventHandler public void onNpcClick(PlayerInteractAtEntityEvent e) {
        if (e.getRightClicked() instanceof ArmorStand stand &&
            stand.getPersistentDataContainer().has(npcKey, PersistentDataType.BYTE)) {
            e.setCancelled(true); openCalendar(e.getPlayer(), false);
        }
    }
    @EventHandler public void onNpcDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof ArmorStand stand &&
            stand.getPersistentDataContainer().has(npcKey, PersistentDataType.BYTE)) e.setCancelled(true);
    }
}
