package com.taskflow.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.taskflow.common.ErrorCode;
import com.taskflow.common.exception.BusinessException;
import com.taskflow.dto.ChangePasswordRequest;
import com.taskflow.dto.UpdateProfileRequest;
import com.taskflow.entity.SysUser;
import com.taskflow.mapper.SysUserMapper;
import com.taskflow.service.UserService;
import com.taskflow.vo.UserVO;
import java.util.regex.Pattern;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserServiceImpl implements UserService {

    private static final Pattern AVATAR_PATH_PATTERN = Pattern.compile(
            "^/?static/(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_-]+\\.(?:png|jpe?g|gif|webp|svg)$",
            Pattern.CASE_INSENSITIVE);
    private static final int MAX_PROFILE_TEXT_LENGTH = 255;

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public UserServiceImpl(SysUserMapper userMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public UserVO getCurrentUser(Long userId) {
        return toVO(requireUser(userId));
    }

    @Override
    public UserVO updateCurrentUser(Long userId, UpdateProfileRequest request) {
        requireUser(userId);
        validateProfileUpdate(request);

        boolean hasChanges = false;
        LambdaUpdateWrapper<SysUser> update = Wrappers.<SysUser>lambdaUpdate()
                .eq(SysUser::getId, userId);
        if (request.isNicknameProvided()) {
            update.set(SysUser::getNickname, request.getNickname());
            hasChanges = true;
        }
        if (request.isAvatarProvided()) {
            update.set(SysUser::getAvatar, request.getAvatar());
            hasChanges = true;
        }
        if (hasChanges) {
            userMapper.update(null, update);
        }
        return toVO(requireUser(userId));
    }

    @Override
    public void changePassword(Long userId, ChangePasswordRequest request) {
        SysUser user = requireUser(userId);
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "旧密码错误");
        }
        if (request.getNewPassword().equals(request.getOldPassword())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "新密码不能与旧密码相同");
        }

        LambdaUpdateWrapper<SysUser> update = Wrappers.<SysUser>lambdaUpdate()
                .eq(SysUser::getId, userId)
                .set(SysUser::getPassword, passwordEncoder.encode(request.getNewPassword()));
        userMapper.update(null, update);
    }

    private void validateProfileUpdate(UpdateProfileRequest request) {
        if (request.isNicknameProvided()) {
            String nickname = request.getNickname();
            if (nickname == null || nickname.isBlank() || nickname.length() > 50) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "昵称不能为空且长度需为 1~50 个字符");
            }
        }
        if (request.isAvatarProvided()) {
            String avatar = request.getAvatar();
            if (avatar != null
                    && (avatar.length() > MAX_PROFILE_TEXT_LENGTH
                            || !AVATAR_PATH_PATTERN.matcher(avatar).matches())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "头像仅支持不超过 255 个字符的静态预设头像路径");
            }
        }
    }

    private SysUser requireUser(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "登录状态已失效，请重新登录");
        }
        return user;
    }

    private UserVO toVO(SysUser user) {
        return new UserVO(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                user.getAvatar(),
                user.getRole(),
                user.getStatus(),
                user.getCreateTime());
    }
}
