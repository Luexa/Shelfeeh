package sh.lue.shelfeeh;

import org.bukkit.event.Listener;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import sh.lue.shelfeeh.listener.PlayerListener;

public final class Shelfeeh extends JavaPlugin {
    private static Shelfeeh instance;

    @Override
    public void onLoad() {
        instance = this;
    }

    @Override
    public void onEnable() {
        registerListeners(
                new PlayerListener()
        );
    }

    @NotNull
    public static Shelfeeh getInstance() {
        return instance;
    }

    private void registerListeners(Listener... listeners) {
        final PluginManager manager = getServer().getPluginManager();

        for (final Listener listener : listeners) {
            manager.registerEvents(listener, this);
        }
    }
}
