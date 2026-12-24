package com.taskflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("user_setting")
public class UserSetting {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Integer reminderEnabled;
    private Integer todayReminderEnabled;
    private Integer dueSoonReminderEnabled;
    private Integer overdueReminderEnabled;
    private String defaultTaskView;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Integer getReminderEnabled() {
        return reminderEnabled;
    }

    public void setReminderEnabled(Integer reminderEnabled) {
        this.reminderEnabled = reminderEnabled;
    }

    public Integer getTodayReminderEnabled() {
        return todayReminderEnabled;
    }

    public void setTodayReminderEnabled(Integer todayReminderEnabled) {
        this.todayReminderEnabled = todayReminderEnabled;
    }

    public Integer getDueSoonReminderEnabled() {
        return dueSoonReminderEnabled;
    }

    public void setDueSoonReminderEnabled(Integer dueSoonReminderEnabled) {
        this.dueSoonReminderEnabled = dueSoonReminderEnabled;
    }

    public Integer getOverdueReminderEnabled() {
        return overdueReminderEnabled;
    }

    public void setOverdueReminderEnabled(Integer overdueReminderEnabled) {
        this.overdueReminderEnabled = overdueReminderEnabled;
    }

    public String getDefaultTaskView() {
        return defaultTaskView;
    }

    public void setDefaultTaskView(String defaultTaskView) {
        this.defaultTaskView = defaultTaskView;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }
}
