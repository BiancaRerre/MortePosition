package re.bia.morteposition;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Plugin "MortePosition" (package re.bia.morteposition), para Paper/Spigot.
 *
 * O que ele faz:
 * - Quando um jogador morre, ele recebe no chat (só ele) a coordenada
 *   da morte, o mundo/dimensão e a data e hora.
 * - Ao renascer, a coordenada é repetida uma vez, porque na tela de
 *   morte o chat fica escondido e é fácil perder a mensagem.
 * - Toda morte é salva num log: plugins/MortePosition/mortes.log
 *   com jogador, data e hora, mundo, coordenada e causa da morte.
 * - Comando /morte mostra de novo a sua última morte desta sessão.
 *
 * Horários no fuso America/Sao_Paulo.
 */
public final class MortePositionPlugin extends JavaPlugin implements Listener {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm:ss");
    private static final DateTimeFormatter LOG_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private File logFile;
    private final Map<UUID, DeathRecord> lastDeathByPlayer = new HashMap<UUID, DeathRecord>();

    @Override
    public void onEnable() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().warning("Não consegui criar a pasta " + getDataFolder());
        }
        logFile = new File(getDataFolder(), "mortes.log");
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("MortePosition ativado. Log de mortes em " + logFile.getPath());
    }

    @Override
    public void onDisable() {
        getLogger().info("MortePosition desativado.");
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        Location location = player.getLocation();
        long now = System.currentTimeMillis();

        String cause = describeCause(player);
        String deathMessage = event.getDeathMessage();
        if (deathMessage != null) {
            deathMessage = ChatColor.stripColor(deathMessage);
        }

        DeathRecord record = new DeathRecord(
                player.getName(),
                location.getWorld() != null ? location.getWorld().getName() : "?",
                dimensionName(location.getWorld()),
                location.getBlockX(),
                location.getBlockY(),
                location.getBlockZ(),
                now,
                cause,
                deathMessage);
        lastDeathByPlayer.put(player.getUniqueId(), record);

        // Só quem morreu recebe a coordenada.
        sendDeathMessage(player, record, false);
        saveToLog(record);
        getLogger().info(record.toLogLine());
    }

    @EventHandler
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        DeathRecord record = lastDeathByPlayer.get(event.getPlayer().getUniqueId());
        if (record != null) {
            // Repete ao renascer: na tela de morte o chat fica escondido.
            sendDeathMessage(event.getPlayer(), record, true);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("morte")) {
            return false;
        }
        if (!(sender instanceof Player)) {
            sender.sendMessage("Esse comando só funciona dentro do jogo.");
            return true;
        }
        Player player = (Player) sender;
        DeathRecord record = lastDeathByPlayer.get(player.getUniqueId());
        if (record == null) {
            player.sendMessage("§d[MortePosition] §fVocê ainda não morreu nesta sessão. Continue assim! :)");
        } else {
            sendDeathMessage(player, record, true);
        }
        return true;
    }

    private void sendDeathMessage(Player player, DeathRecord record, boolean reminder) {
        player.sendMessage("§d[MortePosition] §f" + (reminder
                ? "Sua última morte foi em:"
                : "Você morreu em:"));
        player.sendMessage("§f  Mundo: §e" + record.dimension + " §7(" + record.worldName + ")");
        player.sendMessage("§f  Coordenada: §eX " + record.x + "  Y " + record.y + "  Z " + record.z);
        player.sendMessage("§f  Data e hora: §e" + format(record.epochMillis));
        player.sendMessage("§7  (use /morte pra ver de novo)");
    }

    /** Acrescenta uma linha ao mortes.log (sincronizado: mortes podem vir juntas). */
    private synchronized void saveToLog(DeathRecord record) {
        try {
            String line = record.toLogLine() + "\n";
            Files.write(logFile.toPath(), line.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            getLogger().warning("Não consegui salvar no log de mortes: " + e.getMessage());
        }
    }

    /** Causa da morte em português, com o nome técnico entre parênteses. */
    private String describeCause(Player player) {
        EntityDamageEvent lastDamage = player.getLastDamageCause();
        if (lastDamage == null) {
            return "desconhecida";
        }
        EntityDamageEvent.DamageCause cause = lastDamage.getCause();
        String description = translateCause(cause) + " (" + cause.name() + ")";

        if (lastDamage instanceof EntityDamageByEntityEvent) {
            Entity damager = ((EntityDamageByEntityEvent) lastDamage).getDamager();
            if (damager != null) {
                String damagerName = damager instanceof Player
                        ? ((Player) damager).getName()
                        : damager.getType().name().toLowerCase().replace('_', ' ');
                description += " por " + damagerName;
            }
        }
        return description;
    }

    private String translateCause(EntityDamageEvent.DamageCause cause) {
        switch (cause) {
            case FALL: return "queda";
            case LAVA: return "lava";
            case DROWNING: return "afogamento";
            case ENTITY_ATTACK:
            case ENTITY_SWEEP_ATTACK: return "ataque de entidade";
            case PROJECTILE: return "projétil";
            case FIRE: return "fogo";
            case FIRE_TICK: return "queimadura";
            case BLOCK_EXPLOSION:
            case ENTITY_EXPLOSION: return "explosão";
            case VOID: return "vazio";
            case SUFFOCATION: return "sufocamento";
            case STARVATION: return "fome";
            case POISON: return "veneno";
            case MAGIC: return "magia";
            case WITHER: return "efeito wither";
            case FALLING_BLOCK: return "bloco caindo";
            case LIGHTNING: return "raio";
            case FREEZE: return "congelamento";
            case CONTACT: return "contato (cacto, arbusto de bagas...)";
            case CRAMMING: return "esmagamento";
            case DRAGON_BREATH: return "sopro do dragão";
            case DRYOUT: return "ressecamento";
            case FLY_INTO_WALL: return "batida na parede voando";
            case HOT_FLOOR: return "chão quente (bloco de magma)";
            case KILL: return "comando /kill";
            case MELTING: return "derretimento";
            case SONIC_BOOM: return "explosão sônica do Warden";
            case SUICIDE: return "suicídio";
            case THORNS: return "espinhos";
            case WORLD_BORDER: return "borda do mundo";
            default: return cause.name().toLowerCase().replace('_', ' ');
        }
    }

    private String dimensionName(World world) {
        if (world == null) {
            return "?";
        }
        switch (world.getEnvironment()) {
            case NETHER: return "Nether";
            case THE_END: return "The End";
            case NORMAL: return "Overworld";
            default: return world.getName();
        }
    }

    private static String format(long epochMillis) {
        return ZonedDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZONE).format(FORMATTER);
    }

    private static String formatForLog(long epochMillis) {
        return ZonedDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZONE).format(LOG_FORMATTER);
    }

    /** Dados de uma morte, guardados pra repetir no respawn e no /morte. */
    private static final class DeathRecord {
        final String playerName;
        final String worldName;
        final String dimension;
        final int x;
        final int y;
        final int z;
        final long epochMillis;
        final String cause;
        final String deathMessage;

        DeathRecord(String playerName, String worldName, String dimension,
                    int x, int y, int z, long epochMillis, String cause, String deathMessage) {
            this.playerName = playerName;
            this.worldName = worldName;
            this.dimension = dimension;
            this.x = x;
            this.y = y;
            this.z = z;
            this.epochMillis = epochMillis;
            this.cause = cause;
            this.deathMessage = deathMessage;
        }

        String toLogLine() {
            StringBuilder line = new StringBuilder();
            line.append('[').append(formatForLog(epochMillis)).append("] ");
            line.append(playerName).append(" morreu");
            line.append(" | mundo: ").append(worldName).append(" (").append(dimension).append(')');
            line.append(" | coordenada: X ").append(x).append(" Y ").append(y).append(" Z ").append(z);
            line.append(" | causa: ").append(cause);
            if (deathMessage != null && !deathMessage.isEmpty()) {
                line.append(" | mensagem: ").append(deathMessage);
            }
            return line.toString();
        }
    }
}
