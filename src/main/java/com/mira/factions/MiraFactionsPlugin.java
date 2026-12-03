package com.mira.factions;

import com.mira.factions.api.*;
import com.mira.factions.command.*;
import com.mira.factions.gui.FTopPodiumService;
import com.mira.factions.gui.FTopHologramService;
import com.mira.factions.gui.FactionGuiService;
import com.mira.factions.gui.FactionBankGui;
import com.mira.factions.gui.FactionTopBreakdownGui;
import com.mira.factions.hook.MiraFactionsPlaceholderExpansion;
import com.valkyria.factions.hook.ValkyriaFactionsPlaceholderExpansion;
import com.mira.factions.hook.MiraSpawnersValueBridge;
import com.mira.factions.listener.*;
import com.mira.factions.service.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/** Legacy Java API class kept for existing integrations during the staged rename. */
public class MiraFactionsPlugin extends JavaPlugin {
    private static final LegacyComponentSerializer AMPERSAND = LegacyComponentSerializer.legacyAmpersand();
    private FactionService factions;
    private EconomyHook economy;
    private FactionHistoryService history;
    private FactionLandValueService landValue;
    private FactionSeasonService seasons;
    private FTopHologramService ftopHologram;

    @Override
    public void onEnable() {
        ValkyriaFactionsDataMigration.migrate(this);
        saveDefaultConfig();
        economy = new EconomyHook(this);
        factions = new FactionService(this, economy);
        history = new FactionHistoryService(this);
        landValue = new FactionLandValueService(this);
        seasons = new FactionSeasonService(this);
        history.initializeBanks(factions.all());
        FactionGuiService gui = new FactionGuiService(this, factions);
        FactionBankGui bankGui = new FactionBankGui(this, factions);
        FactionTopBreakdownGui topGui = new FactionTopBreakdownGui(this);
        if (!new java.io.File(getDataFolder(), "upgrade-prices.yml").isFile()) saveResource("upgrade-prices.yml", false);
        FTopPodiumService podium = new FTopPodiumService(this, factions, landValue, seasons);
        ftopHologram = new FTopHologramService(this, factions, landValue);

        FactionHistoryListener historyListener = new FactionHistoryListener(this, factions, history, landValue);
        FactionSeasonListener seasonListener = new FactionSeasonListener(this, factions, landValue, seasons);
        installMiraShopPriceBridge();
        if (getServer().getPluginManager().isPluginEnabled("MiraSpawners")) {
            getServer().getPluginManager().registerEvents(new MiraSpawnersValueBridge(landValue), this);
            getLogger().info("MiraSpawners FTop land-value bridge enabled.");
        }
        getServer().getPluginManager().registerEvents(new FTopAssetChangeListener(landValue), this);
        getServer().getPluginManager().registerEvents(new FactionHistoryAliasListener(), this);
        getServer().getPluginManager().registerEvents(historyListener, this);
        getServer().getPluginManager().registerEvents(new FactionHistoryTabListener(), this);
        getServer().getPluginManager().registerEvents(new FactionAdminAuditListener(this, factions, history), this);
        getServer().getPluginManager().registerEvents(bankGui, this);
        getServer().getPluginManager().registerEvents(topGui, this);
        getServer().getPluginManager().registerEvents(new FactionListener(this, factions, gui), this);
        getServer().getPluginManager().registerEvents(new ProtectedZoneListener(this, factions), this);
        getServer().getPluginManager().registerEvents(new AdminFactionClaimListener(this, factions), this);
        getServer().getPluginManager().registerEvents(new FactionFlightDelegationListener(this, factions), this);
        getServer().getPluginManager().registerEvents(new FactionUpgradeAuditListener(this, factions, history), this);
        getServer().getPluginManager().registerEvents(new FactionUpgradeListener(this, factions), this);
        getServer().getPluginManager().registerEvents(new FactionOperatorListener(this, factions, landValue, bankGui), this);
        getServer().getPluginManager().registerEvents(seasonListener, this);
        getServer().getPluginManager().registerEvents(podium, this);
        getServer().getPluginManager().registerEvents(new FactionSeasonCommandListener(this, factions, seasons, podium), this);

        FactionCommand factionExecutor = new FactionCommand(this, factions, gui, bankGui, topGui);
        PluginCommand factionCommand = getCommand("faction");
        if (factionCommand == null) throw new IllegalStateException("faction command missing from plugin.yml");
        factionCommand.setExecutor(factionExecutor);
        factionCommand.setTabCompleter(factionExecutor);

        FactionAdminCommand adminExecutor = new FactionAdminCommand(this, factions, ftopHologram);
        PluginCommand adminCommand = getCommand("factionadmin");
        if (adminCommand == null) throw new IllegalStateException("factionadmin command missing from plugin.yml");
        adminCommand.setExecutor(adminExecutor);
        adminCommand.setTabCompleter(adminExecutor);

        MiraFactionsApi api = new MiraFactionsApiImpl(factions);
        getServer().getServicesManager().register(MiraFactionsApi.class, api, this, ServicePriority.Normal);

        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            try {
                new MiraFactionsPlaceholderExpansion(this, factions, landValue).register();
                new ValkyriaFactionsPlaceholderExpansion(this, factions, landValue).register();
                getLogger().info("PlaceholderAPI expansion registered.");
            } catch (Throwable throwable) {
                getLogger().warning("Could not register PlaceholderAPI expansion: " + throwable.getMessage());
            }
        }

        long regenTicks = Math.max(1L, getConfig().getLong("power.regen-minutes", 5L)) * 60L * 20L;
        Bukkit.getScheduler().runTaskTimer(this, factions::regeneratePower, regenTicks, regenTicks);
        Bukkit.getScheduler().runTaskTimer(this, factions::cleanupExpiredInvites, 1200L, 1200L);
        Bukkit.getScheduler().runTaskTimer(this, factions::processDailyEconomy, 20L * 60L, 20L * 60L * 60L);
        Bukkit.getScheduler().runTaskTimer(this, () -> history.pollBanks(factions.all()), 20L, 20L);
        long valueHistoryTicks = Math.max(1L, getConfig().getLong("history.value-snapshot-minutes", 10L)) * 60L * 20L;
        Bukkit.getScheduler().runTaskTimer(this, historyListener::snapshotValues, 40L, valueHistoryTicks);
        long seasonTicks = Math.max(1L, getConfig().getLong("seasons.snapshot-minutes", 10L)) * 60L * 20L;
        Bukkit.getScheduler().runTaskTimer(this, seasonListener::snapshotAll, 60L, seasonTicks);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) factions.renderSeeChunk(player);
        }, 10L, 10L);

        long passiveFtopTicks = Math.max(1L, getConfig().getLong("ftop.passive-check-seconds", 10L)) * 20L;
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) landValue.refreshLoadedAround(player);
        }, passiveFtopTicks, passiveFtopTicks);
        Bukkit.getScheduler().runTaskTimer(this, landValue::flushIfDirty, 20L * 60L, 20L * 60L);
        Bukkit.getScheduler().runTaskTimer(this, ftopHologram::refresh, 40L, 20L * 30L);

        getLogger().info("ValkyriaFactions v" + getPluginMeta().getVersion() + " enabled with " + factions.all().size() + " faction(s). Season: " + seasons.currentSeason());
    }

    private void installMiraShopPriceBridge() {
        if (!getServer().getPluginManager().isPluginEnabled("MiraShop")) return;
        try {
            Class<?> bridgeType = Class.forName("com.mira.factions.hook.MiraShopPriceBridge");
            var constructor = bridgeType.getConstructor(MiraFactionsPlugin.class, FactionLandValueService.class);
            Object bridge = constructor.newInstance(this, landValue);
            if (bridge instanceof org.bukkit.event.Listener listener) {
                getServer().getPluginManager().registerEvents(listener, this);
                getLogger().info("MiraShop cached spawner price bridge enabled.");
            }
        } catch (Throwable throwable) {
            getLogger().warning("MiraShop price integration unavailable: " + throwable.getMessage());
        }
    }

    @Override
    public void onDisable() {
        if (landValue != null) landValue.shutdown();
        if (factions != null) {
            factions.releaseAllSpecialZoneChunkTickets();
            factions.save();
        }
        getServer().getServicesManager().unregisterAll(this);
    }

    public Component component(String raw) { return AMPERSAND.deserialize(raw == null ? "" : raw); }
    public void msg(CommandSender sender, String raw) { sender.sendMessage(component(getConfig().getString("prefix", "&5&lValkyria &8>> &r") + raw)); }
    public FactionService factions() { return factions; }
    public EconomyHook economy() { return economy; }
    public FactionHistoryService history() { return history; }
    public FactionLandValueService landValue() { return landValue; }
    public FactionSeasonService seasons() { return seasons; }
    public FTopHologramService ftopHologram() { return ftopHologram; }

    public void validateSeasonReset(String target, String season) {
        if (!"FACTIONS".equals(target) || season == null || !season.matches("[A-Za-z0-9_-]{1,48}") || !org.bukkit.Bukkit.isPrimaryThread() || !org.bukkit.Bukkit.getOnlinePlayers().isEmpty() || factions == null)
            throw new IllegalStateException("Invalid seasonal reset or active players");
    }
    public void resetSeasonData(String target, String season) throws Exception {
        validateSeasonReset(target, season);
        factions.resetSeasonalFactions();
    }
}
