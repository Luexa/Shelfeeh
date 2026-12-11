package sh.lue.shelfeeh.listener;

import org.bukkit.block.ChiseledBookshelf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;
import sh.lue.shelfeeh.manager.PlayerManager;

public class PlayerListener implements Listener {
    @EventHandler
    public void onHit(@NotNull BlockDamageEvent event) {
        if (event.getBlock().getState() instanceof ChiseledBookshelf) {
            PlayerManager.getInstance().register(event.getPlayer());
        }
    }

    @EventHandler
    public void onQuit(@NotNull PlayerQuitEvent event) {
        PlayerManager.getInstance().deregister(event.getPlayer());
    }
}
