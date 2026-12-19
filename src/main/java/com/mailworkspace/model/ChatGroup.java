package com.mailworkspace.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.mailworkspace.util.ValidationUtil;

public class ChatGroup {
    private int groupId;
    private String groupName;
    private String createdBy;
    private LocalDateTime createdAt;
    private List<String> members = new ArrayList<>();

    public ChatGroup() {
    }

    public ChatGroup(int groupId, String groupName, String createdBy, List<String> members) {
        this.groupId = groupId;
        this.groupName = groupName;
        this.createdBy = createdBy;
        this.members = (members == null) ? new ArrayList<>() : new ArrayList<>(members);
    }

    public int getGroupId() {
        return groupId;
    }

    public void setGroupId(int groupId) {
        this.groupId = groupId;
    }

    public String getGroupName() {
        return groupName == null ? "" : groupName;
    }

    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }

    public String getCreatedBy() {
        return createdBy == null ? "" : createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<String> getMembers() {
        return members;
    }

    public void setMembers(List<String> members) {
        this.members = (members == null) ? new ArrayList<>() : new ArrayList<>(members);
    }

    @JsonIgnore
    public String getFormattedCreatedAt() {
        return ValidationUtil.formatTime(createdAt);
    }
}
