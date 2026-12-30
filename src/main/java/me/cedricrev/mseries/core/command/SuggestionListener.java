package me.cedricrev.mseries.core.command;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerHideEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerShowEntityEvent;

final class SuggestionListener implements Listener {

    private final PlayerSuggestions suggestions;

    SuggestionListener(PlayerSuggestions suggestions) {
        this.suggestions = suggestions;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        this.suggestions.requestRefresh();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        this.suggestions.forget(event.getPlayer().getUniqueId());
        this.suggestions.requestRefresh();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onHide(PlayerHideEntityEvent event) {
        if (event.getEntity() instanceof Player) {
            this.suggestions.requestRefresh();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onShow(PlayerShowEntityEvent event) {
        if (event.getEntity() instanceof Player) {
            this.suggestions.requestRefresh();
        }
    }
}
