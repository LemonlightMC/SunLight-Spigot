package su.nightexpress.sunlight.moduleImpl.chat.discord;

import github.scarsz.discordsrv.DiscordSRV;
import github.scarsz.discordsrv.api.ListenerPriority;
import github.scarsz.discordsrv.api.Subscribe;
import github.scarsz.discordsrv.api.events.GameChatMessagePreProcessEvent;
import github.scarsz.discordsrv.dependencies.jda.api.entities.TextChannel;

import su.nightexpress.nightcore.manager.SimpleManager;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.moduleImpl.chat.ChatModule;
import su.nightexpress.sunlight.moduleImpl.chat.channel.ChatChannel;

public class DiscordHandler extends SimpleManager<SunLightPlugin> {

    // private final ChatModule module;

    public DiscordHandler(SunLightPlugin plugin, ChatModule module) {
        super(plugin);
        // this.module = module;
    }

    @Override
    protected void onLoad() {
        DiscordSRV.api.subscribe(this);
    }

    @Override
    protected void onShutdown() {
        DiscordSRV.api.unsubscribe(this);
    }

    public void sendToChannel(ChatChannel channel, String message) {
        TextChannel textChannel = DiscordSRV.getPlugin().getDestinationTextChannelForGameChannelName(channel.getId());
        if (textChannel != null) {
            textChannel.sendMessage(message).queue();
        }
    }

    // From in-game to Discord
    @Subscribe(priority = ListenerPriority.HIGHEST)
    public void onChatMessageFromInGame(GameChatMessagePreProcessEvent event) {
        event.setCancelled(true);
    }

    // From Discord to in-game
    /*
     * @Subscribe(priority = ListenerPriority.HIGHEST)
     * public void onChatMessageFromDiscord(DiscordGuildMessagePreProcessEvent
     * event) {
     * event.setCancelled(true);
     * 
     * UUID playerId =
     * DiscordSRV.getPlugin().getAccountLinkManager().getUuid(event.getAuthor().
     * getId());
     * if (playerId == null) return;
     * 
     * String channelId =
     * DiscordSRV.getPlugin().getDestinationGameChannelNameForTextChannel(event.
     * getChannel());
     * ChatChannel channel = this.module.getChannelRepository().getById(channelId);
     * if (channel == null) return;
     * 
     * SunUser user = plugin.userManager().getOrFetch(playerId).join().orElse(null);
     * if (user == null) return;
     * 
     * String message = event.getMessage().getContentRaw();
     * }
     */
}
