package com.edushare.notification.push;

import com.edushare.notification.dto.NotificationPushEvent;
import com.edushare.notification.dto.RedisPushMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

/**
 * Redis Pub/Sub 广播通道：把「接收者 userId + 推送事件」发布到 Redis 频道，
 * 每个应用实例都订阅该频道，收到消息后交给本机 SSE 投递逻辑处理。
 *
 * 仅在 edushare.notification.redis.enabled=true 时装配；enabled=false 时不创建本 bean，
 * 不会触发任何 Redis 连接，单实例行为与改动前完全一致。
 */
@Component
@ConditionalOnProperty(name = "edushare.notification.redis.enabled", havingValue = "true", matchIfMissing = false)
public class RedisNotificationBroadcaster {

    private static final Logger log = LoggerFactory.getLogger(RedisNotificationBroadcaster.class);

    private final StringRedisTemplate stringRedisTemplate;
    private final RedisConnectionFactory connectionFactory;
    private final ObjectMapper objectMapper;
    private final String channel;

    /** 本机投递回调，由 CompositeNotificationPushService 在 @PostConstruct 中注入 */
    private volatile Consumer<RedisPushMessage> localPushHandler;

    /** Redis 不可用时降级为本地投递，避免启动失败 */
    private volatile boolean localFallback = false;

    private RedisMessageListenerContainer listenerContainer;

    public RedisNotificationBroadcaster(StringRedisTemplate stringRedisTemplate,
                                        RedisConnectionFactory connectionFactory,
                                        ObjectMapper objectMapper,
                                        @Value("${edushare.notification.redis.channel:edushare-notification}") String channel) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.connectionFactory = connectionFactory;
        this.objectMapper = objectMapper;
        this.channel = channel;
    }

    /**
     * 注入本机投递逻辑：各实例（含发布者自身）收到广播后都会回调它，
     * 由本机 SseNotificationPushService 判断是否有该 userId 的连接并投递。
     */
    public void setLocalPushHandler(Consumer<RedisPushMessage> localPushHandler) {
        this.localPushHandler = localPushHandler;
    }

    /** 发布一条广播消息到 Redis 频道 */
    public void publish(Long userId, NotificationPushEvent event) {
        if (userId == null || event == null) {
            return;
        }
        RedisPushMessage message = new RedisPushMessage();
        message.setUserId(userId);
        message.setEvent(event);
        Consumer<RedisPushMessage> handler = localPushHandler;
        if (localFallback) {
            if (handler != null) handler.accept(message);
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(message);
            stringRedisTemplate.convertAndSend(channel, json);
        } catch (Exception e) {
            log.warn("Redis 广播发布失败, userId={}, channel={}, 降级本地投递", userId, channel, e);
            if (handler != null) handler.accept(message);
        }
    }

    /**
     * 注册订阅监听器并启动容器。用 RedisMessageListenerContainer 维持长连接订阅，
     * 而不是从模板借出连接长期占用。
     */
    @PostConstruct
    public void initSubscriber() {
        try {
            listenerContainer = new RedisMessageListenerContainer();
            listenerContainer.setConnectionFactory(connectionFactory);
            listenerContainer.addMessageListener((message, pattern) -> {
                try {
                    String json = new String(message.getBody(), StandardCharsets.UTF_8);
                    RedisPushMessage pushMessage = objectMapper.readValue(json, RedisPushMessage.class);
                    Consumer<RedisPushMessage> handler = localPushHandler;
                    if (handler != null) {
                        handler.accept(pushMessage);
                    }
                } catch (Exception e) {
                    log.warn("Redis 广播消息反序列化/处理失败, channel={}", channel, e);
                }
            }, new ChannelTopic(channel));
            listenerContainer.afterPropertiesSet();
            listenerContainer.start();
            localFallback = false;
            log.info("Redis 通知广播订阅已启动, channel={}", channel);
        } catch (Exception e) {
            localFallback = true;
            try {
                if (listenerContainer != null) listenerContainer.stop();
            } catch (Exception ignored) {
                // 忽略停止失败，避免掩盖原始 Redis 异常
            }
            listenerContainer = null;
            log.warn("Redis 不可用，通知广播降级为本地 SSE 投递, channel={}", channel, e);
        }
    }

    @PreDestroy
    public void destroySubscriber() {
        if (listenerContainer != null) {
            try {
                listenerContainer.stop();
            } catch (Exception e) {
                log.warn("停止 Redis 广播订阅失败, channel={}", channel, e);
            }
        }
    }
}
