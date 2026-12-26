package com.edushare.system.service;

import com.edushare.system.dto.UserBriefDto;
import java.util.List;

/** 用户社交业务契约：用户搜索 + 关注关系 */
public interface UserSocialService {
    /** 搜索可关注用户：已认证、启用、排除自己，keyword 匹配昵称/账号；onlySchool=true 仅本校用户 */
    List<UserBriefDto> searchUsers(Long currentUserId, String keyword, Boolean onlySchool);
    /** 关注用户（幂等） */
    void follow(Long userId, Long targetUserId);
    /** 取消关注 */
    void unfollow(Long userId, Long targetUserId);
    /** 是否已关注 */
    boolean isFollowing(Long userId, Long targetUserId);
    /** 我关注的用户列表；onlySchool=true 仅本校用户 */
    List<UserBriefDto> listFollowing(Long userId, Boolean onlySchool);
    /** 关注我的用户列表 */
    List<UserBriefDto> listFollowers(Long userId);
}
