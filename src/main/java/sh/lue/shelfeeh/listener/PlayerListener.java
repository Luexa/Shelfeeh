package sh.lue.shelfeeh.listener;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;
import sh.lue.shelfeeh.Shelfeeh;
import sh.lue.shelfeeh.manager.PlayerManager;

public class PlayerListener implements Listener {
    @EventHandler
    public void onJoin(@NotNull PlayerJoinEvent event) {
        final Player player = event.getPlayer();
        final Shelfeeh shelfeeh = Shelfeeh.getInstance();
        final PlayerManager manager = PlayerManager.getInstance();
        player.getScheduler().runAtFixedRate(
                shelfeeh,
                task -> manager.render(player),
                () -> {},
                1L,
                1L
        );
    }

    @EventHandler
    public void onQuit(@NotNull PlayerQuitEvent event) {
        PlayerManager.getInstance().deregister(event.getPlayer());
    }
}
