package com.taskflow.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;

public class UpdateProfileRequest {

    private String nickname;
    private String avatar;
    private boolean nicknameProvided;
    private boolean avatarProvided;

    public String getNickname() {
        return nickname;
    }

    @JsonSetter("nickname")
    public void setNickname(String nickname) {
        this.nickname = nickname;
        this.nicknameProvided = true;
    }

    public String getAvatar() {
        return avatar;
    }

    @JsonSetter("avatar")
    public void setAvatar(String avatar) {
        this.avatar = avatar;
        this.avatarProvided = true;
    }

    @JsonIgnore
    public boolean isNicknameProvided() {
        return nicknameProvided;
    }

    @JsonIgnore
    public boolean isAvatarProvided() {
        return avatarProvided;
    }
}
