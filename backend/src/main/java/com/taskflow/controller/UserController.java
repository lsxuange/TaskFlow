package com.taskflow.controller;

import com.taskflow.common.R;
import com.taskflow.common.util.SecurityUtils;
import com.taskflow.dto.ChangePasswordRequest;
import com.taskflow.dto.UpdateProfileRequest;
import com.taskflow.service.UserService;
import com.taskflow.vo.UserVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public R<UserVO> getCurrentUser() {
        return R.ok(userService.getCurrentUser(SecurityUtils.currentUserId()));
    }

    @PatchMapping("/me")
    public R<UserVO> updateCurrentUser(@RequestBody UpdateProfileRequest request) {
        return R.ok(userService.updateCurrentUser(SecurityUtils.currentUserId(), request));
    }

    @PutMapping("/me/password")
    public R<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(SecurityUtils.currentUserId(), request);
        return R.ok();
    }
}
