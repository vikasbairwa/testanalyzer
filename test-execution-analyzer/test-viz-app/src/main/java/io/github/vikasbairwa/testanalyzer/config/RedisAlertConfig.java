package io.github.vikasbairwa.testanalyzer.config;

import io.github.vikasbairwa.testanalyzer.service.NotificationBroadcaster;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.data.redis.listener.adapter.MessageListenerAdapter;

@Configuration
@Profile("!test")
public class RedisAlertConfig {

    @Bean
    public MessageListenerAdapter alertMessageListenerAdapter(NotificationBroadcaster broadcaster) {
        return new MessageListenerAdapter(broadcaster, "handleMessage");
    }

    @Bean
    public RedisMessageListenerContainer redisMessageListenerContainer(
            RedisConnectionFactory connectionFactory,
            MessageListenerAdapter alertMessageListenerAdapter,
            @Value("${testviz.alert.redis-channel:test-viz-alerts}") String channelName
    ) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.setTaskExecutor(new SimpleAsyncTaskExecutor("redis-alert-listener-"));
        container.addMessageListener(alertMessageListenerAdapter, new ChannelTopic(channelName));
        return container;
    }
}
