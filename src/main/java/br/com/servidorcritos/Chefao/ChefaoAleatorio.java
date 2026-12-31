package br.com.servidorcritos.chefao;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public final class ChefaoAleatorio extends JavaPlugin implements Listener {
    private final Map<UUID, BossData> bosses = new HashMap<>();
    private BukkitTask spawnTask;
    private BukkitTask abilityTask;
    private boolean spawningEnabled = false;

    private static final EntityType[] BOSS_TYPES = {
            EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER,
            EntityType.CAVE_SPIDER, EntityType.PILLAGER, EntityType.WITCH,
            EntityType.HUSK, EntityType.STRAY, EntityType.VINDICATOR
    };

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("ChefaoAleatorio ativado.");
        startAbilityLoop();
        if (getConfig().getBoolean("spawn-automatico-ao-iniciar", false)) {
            startSpawning();
        }
    }

    @Override
    public void onDisable() {
        if (spawnTask != null) spawnTask.cancel();
        if (abilityTask != null) abilityTask.cancel();
        for (BossData data : bosses.values()) data.bar.removeAll();
        bosses.clear();
    }

    private void startSpawning() {
        if (spawnTask != null) spawnTask.cancel();
        spawningEnabled = true;
        long seconds = Math.max(30L, getConfig().getLong("intervalo-segundos", 300L));
        spawnTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());
            if (online.isEmpty()) return;
            Player target = online.get(ThreadLocalRandom.current().nextInt(online.size()));
            spawnBossInFront(target);
        }, 20L, seconds * 20L);
    }

    private void stopSpawning() {
        spawningEnabled = false;
        if (spawnTask != null) {
            spawnTask.cancel();
            spawnTask = null;
        }
    }

    private void startAbilityLoop() {
        abilityTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (BossData data : new ArrayList<>(bosses.values())) {
                LivingEntity boss = data.entity;
                if (!boss.isValid() || boss.isDead()) {
                    data.bar.removeAll();
                    bosses.remove(boss.getUniqueId());
                    continue;
                }
                data.bar.setProgress(Math.max(0.0, Math.min(1.0,
                        boss.getHealth() / boss.getAttribute(Attribute.MAX_HEALTH).getValue())));
                data.bar.setTitle(ChatColor.DARK_RED + "☠ " + data.name
                        + ChatColor.GOLD + "  Nível " + data.level
                        + ChatColor.RED + "  " + (int) Math.ceil(boss.getHealth()) + " HP");
                data.ticks++;
                if (data.ticks >= data.nextAbility) {
                    useRandomAbility(data);
                    data.ticks = 0;
                    data.nextAbility = ThreadLocalRandom.current().nextInt(8, 14);
                }
            }
        }, 20L, 20L);
    }

    public void spawnBossInFront(Player player) {
        Location base = player.getLocation().clone();
        Vector direction = base.getDirection().setY(0).normalize();
        if (direction.lengthSquared() == 0) direction = new Vector(0, 0, 1);
        Location ahead = base.add(direction.multiply(5));
        World world = player.getWorld();
        Location spawn = world.getHighestBlockAt(ahead).getLocation().add(0.5, 1.0, 0.5);

        // Evita nascer dentro de blocos ou em local muito distante do jogador.
        if (!spawn.getBlock().isPassable() || !spawn.clone().add(0, 1, 0).getBlock().isPassable()) {
            player.sendMessage(ChatColor.RED + "Não encontrei espaço seguro à sua frente para o chefão.");
            return;
        }

        int level = ThreadLocalRandom.current().nextInt(1, 10);
        EntityType type = BOSS_TYPES[ThreadLocalRandom.current().nextInt(BOSS_TYPES.length)];
        Entity spawned = world.spawnEntity(spawn, type);
        if (!(spawned instanceof LivingEntity boss)) {
            spawned.remove();
            return;
        }

        double maxHealth = 20.0 + ((level - 1) * 20.0);
        if (boss.getAttribute(Attribute.MAX_HEALTH) != null) {
            boss.getAttribute(Attribute.MAX_HEALTH).setBaseValue(maxHealth);
        }
        boss.setHealth(maxHealth);
        boss.setRemoveWhenFarAway(false);
        boss.setPersistent(true);

        String mobName = prettyName(type);
        String name = mobName + " Supremo";
        boss.setCustomName(ChatColor.DARK_RED + "☠ " + name + ChatColor.GOLD + " [Nível " + level + "]");
        boss.setCustomNameVisible(true);

        BarColor[] colors = BarColor.values();
        BossBar bar = Bukkit.createBossBar(
                ChatColor.DARK_RED + name + ChatColor.GOLD + " - Nível " + level,
                colors[ThreadLocalRandom.current().nextInt(colors.length)],
                BarStyle.SEGMENTED_10
        );
        bar.setProgress(1.0);
        for (Player nearby : world.getPlayers()) {
            if (nearby.getLocation().distanceSquared(spawn) <=  fortyBlocksSquared()) bar.addPlayer(nearby);
        }

        BossData data = new BossData(boss, bar, name, level);
        data.nextAbility = ThreadLocalRandom.current().nextInt(8, 14);
        bosses.put(boss.getUniqueId(), data);

        player.sendMessage(ChatColor.GOLD + "Um chefão " + ChatColor.DARK_RED + name
                + ChatColor.GOLD + " apareceu à sua frente! Nível " + level
                + " | HP: " + (int) maxHealth);
        world.playSound(spawn, org.bukkit.Sound.ENTITY_WITHER_SPAWN, 0.7f, 1.3f);
    }

    private double fortyBlocksSquared() {
        return 40.0 * 40.0;
    }

    private String prettyName(EntityType type) {
        String raw = type.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        StringBuilder result = new StringBuilder();
        for (String word : raw.split(" ")) {
            if (!result.isEmpty()) result.append(' ');
            result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return result.toString();
    }

    private void useRandomAbility(BossData data) {
        LivingEntity boss = data.entity;
        List<Player> targets = boss.getWorld().getPlayers().stream()
                .filter(p -> p.getLocation().distanceSquared(boss.getLocation()) <= 18 * 18)
                .toList();
        if (targets.isEmpty()) return;

        Player target = targets.get(ThreadLocalRandom.current().nextInt(targets.size()));
        int ability = ThreadLocalRandom.current().nextInt(5);
        switch (ability) {
            case 0 -> {
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, Math.min(2, data.level / 4)));
                target.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 50, 0));
                announceAbility(boss, "Aura sombria!");
            }
            case 1 -> {
                target.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 60, Math.min(1, data.level / 6)));
                target.getWorld().strikeLightningEffect(target.getLocation());
                announceAbility(boss, "Relâmpago tóxico!");
            }
            case 2 -> {
                boss.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, Math.min(2, data.level / 3)));
                boss.addPotionEffect(new PotionEffect(PotionEffectType.INCREASE_DAMAGE, 100, Math.min(2, data.level / 4)));
                announceAbility(boss, "Fúria do chefão!");
            }
            case 3 -> {
                int count = data.level >= 7 ? 3 : 2;
                for (int i = 0; i < count; i++) {
                    Location at = boss.getLocation().clone().add(
                            ThreadLocalRandom.current().nextDouble(-2, 3), 0,
                            ThreadLocalRandom.current().nextDouble(-2, 3));
                    Entity minion = boss.getWorld().spawnEntity(at, EntityType.ZOMBIE);
                    if (minion instanceof LivingEntity living) {
                        living.setCustomName(ChatColor.RED + "Servo do " + data.name);
                        living.setCustomNameVisible(true);
                        living.setRemoveWhenFarAway(true);
                    }
                }
                announceAbility(boss, "Invocação de servos!");
            }
            default -> {
                double heal = Math.min(data.level * 2.0, boss.getAttribute(Attribute.MAX_HEALTH).getValue() - boss.getHealth());
                if (heal > 0) boss.setHealth(Math.min(boss.getAttribute(Attribute.MAX_HEALTH).getValue(), boss.getHealth() + heal));
                announceAbility(boss, "Regeneração!");
            }
        }
    }

    private void announceAbility(LivingEntity boss, String ability) {
        boss.getWorld().getPlayers().stream()
                .filter(p -> p.getLocation().distanceSquared(boss.getLocation()) <= 24 * 24)
                .forEach(p -> p.sendMessage(ChatColor.DARK_RED + "☠ " + ChatColor.GOLD
                        + boss.getName() + ChatColor.YELLOW + " usou: " + ability));
        boss.getWorld().playSound(boss.getLocation(), org.bukkit.Sound.ENTITY_EVOKER_PREPARE_SUMMON, 0.8f, 0.8f);
    }

    @EventHandler
    public void onBossDeath(EntityDeathEvent event) {
        BossData data = bosses.remove(event.getEntity().getUniqueId());
        if (data == null) return;
        data.bar.removeAll();
        event.getDrops().add(new org.bukkit.inventory.ItemStack(org.bukkit.Material.DIAMOND,
                Math.min(9, data.level)));
        event.setDroppedExp(event.getDroppedExp() + data.level * 10);
        for (Player player : event.getEntity().getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(event.getEntity().getLocation()) <= 40 * 40) {
                player.sendMessage(ChatColor.GOLD + "O chefão " + data.name
                        + " foi derrotado! Recompensa: " + Math.min(9, data.level) + " diamante(s).");
            }
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("chefao")) return false;
        if (!sender.hasPermission("chefao.admin")) {
            sender.sendMessage(ChatColor.RED + "Você não tem permissão.");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(ChatColor.YELLOW + "Use: /chefao <start|stop|spawn|reload>");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "start" -> {
                startSpawning();
                sender.sendMessage(ChatColor.GREEN + "Surgimento automático de chefões ativado.");
            }
            case "stop" -> {
                stopSpawning();
                sender.sendMessage(ChatColor.YELLOW + "Surgimento automático de chefões desativado.");
            }
            case "spawn" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(ChatColor.RED + "Use este comando dentro do jogo.");
                    return true;
                }
                spawnBossInFront(player);
            }
            case "reload" -> {
                reloadConfig();
                if (spawningEnabled) startSpawning();
                sender.sendMessage(ChatColor.GREEN + "Configuração recarregada.");
            }
            default -> sender.sendMessage(ChatColor.YELLOW + "Use: /chefao <start|stop|spawn|reload>");
        }
        return true;
    }

    private static final class BossData {
        private final LivingEntity entity;
        private final BossBar bar;
        private final String name;
        private final int level;
        private int ticks = 0;
        private int nextAbility = 10;

        private BossData(LivingEntity entity, BossBar bar, String name, int level) {
            this.entity = entity;
            this.bar = bar;
            this.name = name;
            this.level = level;
        }
    }
}
