package com.example.beyblade;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class BeybladePlugin extends JavaPlugin implements Listener {

    private Map<UUID, ActiveBeyblade> activeBeyblades = new HashMap<>();
    private int taskId;

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("Beyblade Plugin Enabled!");
        
        taskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(this, () -> {
            updateBeyblades();
        }, 0L, 1L);
    }

    @Override
    public void onDisable() {
        Bukkit.getScheduler().cancelTask(taskId);
        for (ActiveBeyblade beyblade : activeBeyblades.values()) {
            beyblade.remove();
        }
        activeBeyblades.clear();
        getLogger().info("Beyblade Plugin Disabled!");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("Only players can use this command!");
            return true;
        }

        Player player = (Player) sender;

        if (command.getName().equalsIgnoreCase("beyblade")) {
            if (args.length == 0) {
                player.sendMessage(ChatColor.GOLD + "=== Beyblade Commands ===");
                player.sendMessage(ChatColor.YELLOW + "/beyblade give <type> - Get a beyblade");
                player.sendMessage(ChatColor.YELLOW + "Types: attack, defense, stamina, balance");
                return true;
            }

            if (args[0].equalsIgnoreCase("give")) {
                if (args.length < 2) {
                    player.sendMessage(ChatColor.RED + "Usage: /beyblade give <type>");
                    return true;
                }

                String type = args[1].toLowerCase();
                ItemStack beyblade = createBeyblade(type);
                
                if (beyblade != null) {
                    player.getInventory().addItem(beyblade);
                    player.sendMessage(ChatColor.GREEN + "You received a " + type + " beyblade!");
                } else {
                    player.sendMessage(ChatColor.RED + "Invalid type! Use: attack, defense, stamina, or balance");
                }
                return true;
            }
        }

        return false;
    }

    private ItemStack createBeyblade(String type) {
        Material material;
        String name;
        int power, defense, stamina;

        switch (type) {
            case "attack":
                material = Material.BLAZE_POWDER;
                name = ChatColor.RED + "Attack Beyblade";
                power = 10;
                defense = 3;
                stamina = 5;
                break;
            case "defense":
                material = Material.IRON_INGOT;
                name = ChatColor.GRAY + "Defense Beyblade";
                power = 4;
                defense = 10;
                stamina = 6;
                break;
            case "stamina":
                material = Material.EMERALD;
                name = ChatColor.GREEN + "Stamina Beyblade";
                power = 5;
                defense = 4;
                stamina = 10;
                break;
            case "balance":
                material = Material.GOLD_INGOT;
                name = ChatColor.YELLOW + "Balance Beyblade";
                power = 7;
                defense = 7;
                stamina = 7;
                break;
            default:
                return null;
        }

        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.GRAY + "Right-click to launch!");
        lore.add(ChatColor.BLUE + "Power: " + power);
        lore.add(ChatColor.AQUA + "Defense: " + defense);
        lore.add(ChatColor.GREEN + "Stamina: " + stamina);
        meta.setLore(lore);
        item.setItemMeta(meta);

        return item;
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();

        if (item == null || !item.hasItemMeta()) {
            return;
        }

        String displayName = item.getItemMeta().getDisplayName();
        if (displayName != null && displayName.contains("Beyblade")) {
            event.setCancelled(true);
            launchBeyblade(player, item);
        }
    }

    private void launchBeyblade(Player player, ItemStack item) {
        if (activeBeyblades.containsKey(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "You already have an active beyblade!");
            return;
        }

        Location loc = player.getLocation().add(player.getLocation().getDirection().multiply(2));
        loc.setY(player.getLocation().getY());

        List<String> lore = item.getItemMeta().getLore();
        int power = extractStat(lore.get(1));
        int defense = extractStat(lore.get(2));
        int stamina = extractStat(lore.get(3));

        ActiveBeyblade beyblade = new ActiveBeyblade(player, loc, item.getType(), power, defense, stamina);
        activeBeyblades.put(player.getUniqueId(), beyblade);

        player.getWorld().playSound(loc, Sound.ENTITY_ENDERDRAGON_FLAP, 1.0f, 2.0f);
        player.sendMessage(ChatColor.GREEN + "Let it rip!");
    }

    private int extractStat(String loreLine) {
        String[] parts = loreLine.split(": ");
        if (parts.length > 1) {
            return Integer.parseInt(ChatColor.stripColor(parts[1]));
        }
        return 5;
    }

    private void updateBeyblades() {
        List<UUID> toRemove = new ArrayList<>();

        for (Map.Entry<UUID, ActiveBeyblade> entry : activeBeyblades.entrySet()) {
            ActiveBeyblade beyblade = entry.getValue();
            beyblade.update();

            if (beyblade.isDead()) {
                toRemove.add(entry.getKey());
            } else {
                for (ActiveBeyblade other : activeBeyblades.values()) {
                    if (other != beyblade && !other.isDead()) {
                        if (beyblade.getLocation().distance(other.getLocation()) < 1.5) {
                            beyblade.collideWith(other);
                        }
                    }
                }
            }
        }

        for (UUID uuid : toRemove) {
            activeBeyblades.get(uuid).remove();
            activeBeyblades.remove(uuid);
        }
    }

    class ActiveBeyblade {
        private Player owner;
        private ArmorStand stand;
        private Location location;
        private Vector velocity;
        private Material material;
        private int power;
        private int defense;
        private int stamina;
        private int currentStamina;
        private float rotation;

        public ActiveBeyblade(Player owner, Location loc, Material material, int power, int defense, int stamina) {
            this.owner = owner;
            this.location = loc;
            this.material = material;
            this.power = power;
            this.defense = defense;
            this.stamina = stamina;
            this.currentStamina = stamina * 100;
            this.rotation = 0;

            double angle = Math.random() * Math.PI * 2;
            this.velocity = new Vector(Math.cos(angle) * 0.3, 0, Math.sin(angle) * 0.3);

            stand = loc.getWorld().spawn(loc, ArmorStand.class);
            stand.setVisible(false);
            stand.setGravity(false);
            stand.setSmall(true);
            stand.setMarker(true);
            stand.setHelmet(new ItemStack(material));
        }

        public void update() {
            currentStamina -= 1;
            rotation += 20;

            if (currentStamina <= 0) {
                return;
            }

            location.add(velocity);
            
            if (Math.abs(location.getX() - owner.getLocation().getX()) > 10) {
                velocity.setX(-velocity.getX());
            }
            if (Math.abs(location.getZ() - owner.getLocation().getZ()) > 10) {
                velocity.setZ(-velocity.getZ());
            }

            velocity.multiply(0.98);

            stand.teleport(location);
            stand.setHeadPose(stand.getHeadPose().add(0, Math.toRadians(rotation), 0));

            Particle particle = currentStamina > 500 ? Particle.FLAME : Particle.SMOKE_NORMAL;
            location.getWorld().spawnParticle(particle, location.clone().add(0, 0.5, 0), 3, 0.3, 0.1, 0.3, 0.01);
        }

        public void collideWith(ActiveBeyblade other) {
            int damage = this.power - other.defense;
            if (damage > 0) {
                other.currentStamina -= damage * 10;
            }

            Vector direction = other.location.toVector().subtract(this.location.toVector()).normalize();
            this.velocity.subtract(direction.multiply(0.2));
            other.velocity.add(direction.multiply(0.2));

            location.getWorld().playSound(location, Sound.BLOCK_ANVIL_LAND, 0.5f, 2.0f);
            location.getWorld().spawnParticle(Particle.EXPLOSION_NORMAL, location, 10);
        }

        public boolean isDead() {
            return currentStamina <= 0;
        }

        public Location getLocation() {
            return location;
        }

        public void remove() {
            if (stand != null) {
                stand.remove();
            }
            if (currentStamina <= 0 && owner != null) {
                owner.sendMessage(ChatColor.RED + "Your beyblade stopped spinning!");
            }
        }
    }
}