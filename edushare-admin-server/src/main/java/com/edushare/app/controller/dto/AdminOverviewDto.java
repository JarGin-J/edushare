package com.edushare.app.controller.dto;

import java.time.LocalDateTime;
import java.util.List;

/** B 端统计总览响应。 */
public class AdminOverviewDto {

    private Long userCount;
    private Long noteCount;
    private Long campusPostCount;
    private Long certifiedUserCount;
    private Long pendingAuditCount;
    private Long todayNewUsers;
    private Long todayNewNotes;
    private Long todayNewPosts;
    /** 近 7 天每日新增用户数；label=yyyy-MM-dd，value=数量。 */
    private List<StatPoint> dailyTrend;
    /** 近 7 天每日新增笔记数。 */
    private List<StatPoint> dailyNotes;
    /** 近 7 天每日新增帖子数。 */
    private List<StatPoint> dailyPosts;
    /** 近 7 天每日新增用户数（与 dailyTrend 同值，便于前端分别取用）。 */
    private List<StatPoint> dailyUsers;
    /** 三个分列的趋势，供前端灵活渲染。 */
    private List<StatPoint> userTrend;
    private List<StatPoint> noteTrend;
    private List<StatPoint> postTrend;
    /** 按学校统计用户数 top 10；label=学校名称，value=用户数，schoolId=学校ID。 */
    private List<StatPoint> schoolDistribution;
    /** 按笔记 auditStatus 分组统计。 */
    private List<StatPoint> auditDistribution;

    /** 复用公共 StatPoint，并补 schoolId/count 字段的 B 端扩展点。 */
    public static class StatPoint {
        private String label;
        private Integer value;
        /** 学校分布用：学校ID。 */
        private Long schoolId;
        /** 数量（与 value 一致，便于前端读取）。 */
        private Integer count;

        public StatPoint() { }

        public StatPoint(String label, int value) {
            this.label = label;
            this.value = value;
            this.count = value;
        }

        public StatPoint(String label, int value, Long schoolId) {
            this.label = label;
            this.value = value;
            this.schoolId = schoolId;
            this.count = value;
        }

        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }

        public Integer getValue() { return value; }
        public void setValue(Integer value) { this.value = value; }

        public Long getSchoolId() { return schoolId; }
        public void setSchoolId(Long schoolId) { this.schoolId = schoolId; }

        public Integer getCount() { return count; }
        public void setCount(Integer count) { this.count = count; }
    }

    public Long getUserCount() { return userCount; }
    public void setUserCount(Long userCount) { this.userCount = userCount; }

    public Long getNoteCount() { return noteCount; }
    public void setNoteCount(Long noteCount) { this.noteCount = noteCount; }

    public Long getCampusPostCount() { return campusPostCount; }
    public void setCampusPostCount(Long campusPostCount) { this.campusPostCount = campusPostCount; }

    public Long getCertifiedUserCount() { return certifiedUserCount; }
    public void setCertifiedUserCount(Long certifiedUserCount) { this.certifiedUserCount = certifiedUserCount; }

    public Long getPendingAuditCount() { return pendingAuditCount; }
    public void setPendingAuditCount(Long pendingAuditCount) { this.pendingAuditCount = pendingAuditCount; }

    public Long getTodayNewUsers() { return todayNewUsers; }
    public void setTodayNewUsers(Long todayNewUsers) { this.todayNewUsers = todayNewUsers; }

    public Long getTodayNewNotes() { return todayNewNotes; }
    public void setTodayNewNotes(Long todayNewNotes) { this.todayNewNotes = todayNewNotes; }

    public Long getTodayNewPosts() { return todayNewPosts; }
    public void setTodayNewPosts(Long todayNewPosts) { this.todayNewPosts = todayNewPosts; }

    public List<StatPoint> getDailyTrend() { return dailyTrend; }
    public void setDailyTrend(List<StatPoint> dailyTrend) { this.dailyTrend = dailyTrend; }

    public List<StatPoint> getDailyNotes() { return dailyNotes; }
    public void setDailyNotes(List<StatPoint> dailyNotes) { this.dailyNotes = dailyNotes; }

    public List<StatPoint> getDailyPosts() { return dailyPosts; }
    public void setDailyPosts(List<StatPoint> dailyPosts) { this.dailyPosts = dailyPosts; }

    public List<StatPoint> getDailyUsers() { return dailyUsers; }
    public void setDailyUsers(List<StatPoint> dailyUsers) { this.dailyUsers = dailyUsers; }

    public List<StatPoint> getUserTrend() { return userTrend; }
    public void setUserTrend(List<StatPoint> userTrend) { this.userTrend = userTrend; }

    public List<StatPoint> getNoteTrend() { return noteTrend; }
    public void setNoteTrend(List<StatPoint> noteTrend) { this.noteTrend = noteTrend; }

    public List<StatPoint> getPostTrend() { return postTrend; }
    public void setPostTrend(List<StatPoint> postTrend) { this.postTrend = postTrend; }

    public List<StatPoint> getSchoolDistribution() { return schoolDistribution; }
    public void setSchoolDistribution(List<StatPoint> schoolDistribution) { this.schoolDistribution = schoolDistribution; }

    public List<StatPoint> getAuditDistribution() { return auditDistribution; }
    public void setAuditDistribution(List<StatPoint> auditDistribution) { this.auditDistribution = auditDistribution; }
}
