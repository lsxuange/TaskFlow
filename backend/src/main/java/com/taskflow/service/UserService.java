package com.taskflow.service;

import com.taskflow.dto.ChangePasswordRequest;
import com.taskflow.dto.UpdateProfileRequest;
import com.taskflow.vo.UserVO;

public interface UserService {

    UserVO getCurrentUser(Long userId);

    UserVO updateCurrentUser(Long userId, UpdateProfileRequest request);

    void changePassword(Long userId, ChangePasswordRequest request);
}
