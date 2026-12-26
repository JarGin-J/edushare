package com.edushare.notification.push;

import com.edushare.notification.dto.NotificationPushEvent;
import com.edushare.notification.dto.RedisPushMessage;
import com.edushare.notification.entity.EduNotification;
import com.edushare.notification.mapper.EduNotificationMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * B 端系统消息发布器：把管理员发出的系统消息落库到 edu_notification，
 * 再通过 Redis Pub/Sub 广播到 C 端频道，由 C 端 SSE 投递给在线用户。
 * 广播失败不影响落库（用户下次拉取仍能收到）；系统消息始终尝试广播，不依赖开关，确保实时推送可靠。
 */
@Service
public class SystemNotificationPublisher {

    private static final Logger log = LoggerFactory.getLogger(SystemNotificationPublisher.class);

    private final EduNotificationMapper notificationMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final String channel;

    public SystemNotificationPublisher(EduNotificationMapper notificationMapper,
                                       StringRedisTemplate stringRedisTemplate,
                                       ObjectMapper objectMapper,
                                       @Value("${edushare.notification.redis.channel:edushare-notification}") String channel) {
        this.notificationMapper = notificationMapper;
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
        this.channel = channel;
    }

    /** 落库一条 SYSTEM 消息，并始终尝试发布到 C 端 SSE 频道（广播失败不影响落库）。 */
    public Long publish(Long userId, String content, Long operatorId, String operatorName) {
        EduNotification notification = new EduNotification();
        notification.setUserId(userId);
        notification.setType("SYSTEM");
        notification.setCommentContent(content);
        notification.setActorId(operatorId);
        notification.setIsRead(0);
        notification.setCreatedAt(LocalDateTime.now(ZoneId.of("Asia/Shanghai")));
        notificationMapper.insert(notification);

        // 始终尝试广播：系统消息必须实时送达，开关默认 false 会导致只落库不推送。
        // 无 Redis / 广播失败时静默降级，用户下次拉取消息列表仍能看到（数据已落库）。
        try {
            NotificationPushEvent event = new NotificationPushEvent();
            event.setNotificationId(notification.getId());
            event.setType("SYSTEM");
            event.setCommentContent(content);
            event.setActorId(operatorId);
            event.setActorName(operatorName);
            event.setCreatedAt(notification.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            RedisPushMessage message = new RedisPushMessage();
            message.setUserId(userId);
            message.setEvent(event);
            stringRedisTemplate.convertAndSend(channel, objectMapper.writeValueAsString(message));
        } catch (Exception e) {
            log.warn("系统消息 Redis 广播失败（已落库，用户下次拉取可见）, userId={}, channel={}", userId, channel, e);
        }
        return notification.getId();
    }
}
