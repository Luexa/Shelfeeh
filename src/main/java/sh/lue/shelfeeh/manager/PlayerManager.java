package sh.lue.shelfeeh.manager;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemEnchantments;
import io.papermc.paper.datacomponent.item.WrittenBookContent;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.Style;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.ChiseledBookshelf;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import sh.lue.shelfeeh.Shelfeeh;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerManager {
    private static final int maxInactiveTicks = 40;
    private static final PlayerManager instance = new PlayerManager();
    private final Map<UUID, DisplayState> displayForPlayers = new ConcurrentHashMap<>();
    private final Map<UUID, ActivePlayer> activePlayers = new ConcurrentHashMap<>();

    private PlayerManager() {}

    @NotNull
    public static PlayerManager getInstance() {
        return instance;
    }

    public void register(@NotNull Player player) {
        final UUID playerUuid = player.getUniqueId();
        final ActivePlayer activePlayer = activePlayers.get(playerUuid);
        if (activePlayer != null) {
            activePlayer.inactiveTicks = 0;
            return;
        }
        final Shelfeeh shelfeeh = Shelfeeh.getInstance();
        final ScheduledTask scheduledTask = player.getScheduler().runAtFixedRate(
                shelfeeh,
                task -> render(player),
                () -> {},
                1L,
                1L
        );
        if (scheduledTask != null) {
            activePlayers.put(playerUuid, new ActivePlayer(scheduledTask));
        }
    }

    private void render(@NotNull Player player) {
        final ActivePlayer activePlayer = activePlayers.get(player.getUniqueId());
        if (activePlayer == null || activePlayer.inactiveTicks > maxInactiveTicks) {
            deregister(player);
            return;
        }
        activePlayer.inactiveTicks += 1;

        final RayTraceResult rayTrace = player.rayTraceBlocks(4.0);
        final Block targetedBlock = rayTrace == null ? null : rayTrace.getHitBlock();
        final BlockFace targetedFace = targetedBlock == null ? null : rayTrace.getHitBlockFace();
        final Vector targetedPos = targetedFace == null ? null : rayTrace.getHitPosition();
        if (targetedPos == null) {
            removeDisplay(player);
            return;
        }
        final BlockState blockState = targetedBlock.getState(false);
        if (!(blockState instanceof ChiseledBookshelf bookshelf)) {
            removeDisplay(player);
            return;
        }
        activePlayer.inactiveTicks = 0;
        if (((org.bukkit.block.data.type.ChiseledBookshelf)bookshelf.getBlockData()).getFacing() != targetedFace) {
            removeDisplay(player);
            return;
        }
        final Location blockLocation = targetedBlock.getLocation();
        final int slot = getSlot(targetedPos, targetedBlock, targetedFace);
        DisplayState display = displayForPlayers.get(player.getUniqueId());
        if (display != null && (!display.location.equals(blockLocation) || display.slot != slot || display.face != targetedFace)) {
            removeDisplay(player);
            display = null;
        }
        if (slot == -1) {
            return;
        }
        final ItemStack stack = bookshelf.getInventory().getItem(slot);
        if (stack == null || stack.isEmpty()) {
            removeDisplay(player);
            return;
        } else if (display != null) {
            return;
        }
        final double yOffset = switch (slot) {
            case 0, 1, 2 -> 0.75;
            case 3, 4, 5 -> 0.25;
            default -> 0.5;
        };
        final double hOffset = switch (slot) {
            case 0, 3 -> 0.1875;
            case 2, 5 -> 0.8125;
            default -> 0.5;
        };
        final double xOffset = switch (targetedFace) {
            case NORTH -> 1.0 - hOffset;
            case SOUTH -> hOffset;
            case EAST -> 1.01;
            default -> -0.01;
        };
        final double zOffset = switch (targetedFace) {
            case EAST -> 1.0 - hOffset;
            case WEST -> hOffset;
            case SOUTH -> 1.01;
            default -> -0.01;
        };
        final World entityWorld = player.getWorld();
        final double entityY = (double)targetedBlock.getY() + yOffset;
        final double entityX = (double)targetedBlock.getX() + xOffset;
        final double entityZ = (double)targetedBlock.getZ() + zOffset;
        TextComponent c = Component.empty().append(stack.effectiveName());
        int lineCount = 1;
        switch (stack.getType()) {
            case WRITTEN_BOOK -> {
                final WrittenBookContent content = stack.getData(DataComponentTypes.WRITTEN_BOOK_CONTENT);
                if (content != null) {
                    c = c.appendNewline().append(Component.translatable(
                            "book.byAuthor",
                            Style.style(NamedTextColor.GRAY),
                            Component.text(content.author())
                    ));
                    lineCount += 1;
                }
            }
            case ENCHANTED_BOOK -> {
                final ItemEnchantments itemEnchantments = stack.getData(DataComponentTypes.STORED_ENCHANTMENTS);
                if (itemEnchantments != null) {
                    final Map<Enchantment, Integer> enchantments = itemEnchantments.enchantments();
                    for (final Map.Entry<Enchantment, Integer> entry : enchantments.entrySet()) {
                        final Enchantment enchantment = entry.getKey();
                        final int level = entry.getValue();
                        TextComponent line = Component.newline().append(enchantment.description());
                        if (enchantment.getMaxLevel() > 1) {
                            line = line.appendSpace();
                            if (level <= 10) {
                                line = line.append(Component.translatable("enchantment.level." + level));
                            } else {
                                line = line.append(Component.text(level));
                            }
                        }
                        line = line.applyFallbackStyle(Style.style(NamedTextColor.GRAY));
                        c = c.append(line);
                        lineCount += 1;
                    }
                }
            }
        }
        final float translationY = -(float)lineCount * 0.125f;
        final TextComponent finalC = c;
        final TextDisplay entity = entityWorld.spawn(
                new Location(entityWorld, entityX, entityY, entityZ),
                TextDisplay.class,
                e -> {
                    e.setVisibleByDefault(false);
                    e.setPersistent(false);
                    e.setBackgroundColor(Color.fromARGB(128, 0, 0, 0));
                    e.setSeeThrough(true);
                    e.setBillboard(Display.Billboard.CENTER);
                    e.setTransformation(new Transformation(
                            new Vector3f(0.0f, translationY, 0.0f),
                            new AxisAngle4f(),
                            new Vector3f(1.0f, 1.0f, 1.0f),
                            new AxisAngle4f()
                    ));
                    e.text(finalC);
                }
        );
        player.showEntity(Shelfeeh.getInstance(), entity);
        display = new DisplayState(entity, blockLocation, slot, targetedFace);
        displayForPlayers.put(player.getUniqueId(), display);
    }

    private static int getSlot(@NotNull Vector targetedPos, @NotNull Block targetedBlock, @NotNull BlockFace targetedFace) {
        final double relativeY = targetedPos.getY() - (double)targetedBlock.getY();
        final double relativeX = switch (targetedFace) {
            case NORTH -> (double)(targetedBlock.getX() + 1) - targetedPos.getX();
            case SOUTH -> targetedPos.getX() - (double)targetedBlock.getX();
            case EAST -> (double)(targetedBlock.getZ() + 1) - targetedPos.getZ();
            case WEST -> targetedPos.getZ() - (double)targetedBlock.getZ();
            default -> 0.0;
        };
        if (relativeY > 0.03125 && relativeY < 0.5) {
            if (relativeX > 0.03125 && relativeX < 0.34375) {
                return 3;
            } else if (relativeX > 0.34375 && relativeX < 0.65625) {
                return 4;
            } else if (relativeX > 0.65625 && relativeX < 0.96875) {
                return 5;
            }
        } else if (relativeY > 0.5 && relativeY < 0.96875) {
            if (relativeX > 0.03125 && relativeX < 0.34375) {
                return 0;
            } else if (relativeX > 0.34375 && relativeX < 0.65625) {
                return 1;
            } else if (relativeX > 0.65625 && relativeX < 0.96875) {
                return 2;
            }
        }
        return -1;
    }

    public void deregister(@NotNull Player player) {
        removeDisplay(player);
        final ActivePlayer activePlayer = activePlayers.remove(player.getUniqueId());
        if (activePlayer != null) {
            activePlayer.task.cancel();
        }
    }

    private void removeDisplay(@NotNull Player player) {
        final UUID uuid = player.getUniqueId();
        final DisplayState display = displayForPlayers.remove(uuid);
        if (display == null) {
            return;
        }
        final Entity displayEntity = display.entity;
        final Shelfeeh shelfeeh = Shelfeeh.getInstance();
        player.hideEntity(shelfeeh, displayEntity);
        displayEntity.getScheduler().run(
                shelfeeh,
                task -> displayEntity.remove(),
                () -> {}
        );
    }

    private record DisplayState(@NotNull Entity entity, @NotNull Location location, int slot, @NotNull BlockFace face) {}

    private static class ActivePlayer {
        @NotNull
        private final ScheduledTask task;
        private int inactiveTicks;

        private ActivePlayer(@NotNull ScheduledTask task) {
            this.task = task;
            this.inactiveTicks = 0;
        }
    }
}
