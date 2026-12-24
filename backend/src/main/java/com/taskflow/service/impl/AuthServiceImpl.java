package com.taskflow.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.taskflow.common.ErrorCode;
import com.taskflow.common.exception.BusinessException;
import com.taskflow.dto.LoginRequest;
import com.taskflow.dto.RegisterRequest;
import com.taskflow.entity.SysUser;
import com.taskflow.entity.TaskCategory;
import com.taskflow.entity.UserSetting;
import com.taskflow.mapper.SysUserMapper;
import com.taskflow.mapper.TaskCategoryMapper;
import com.taskflow.mapper.UserSettingMapper;
import com.taskflow.security.JwtUtil;
import com.taskflow.service.AuthService;
import com.taskflow.vo.LoginUserVO;
import com.taskflow.vo.LoginVO;
import com.taskflow.vo.RegisterVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthServiceImpl implements AuthService {

    private static final String DEFAULT_ROLE = "USER";
    private static final int NORMAL_STATUS = 1;
    private static final String[] DEFAULT_CATEGORY_NAMES = {"学习", "工作", "生活"};
    private static final String[] DEFAULT_CATEGORY_COLORS = {"#4F7CFF", "#FF8A3D", "#34C77B"};

    private final SysUserMapper userMapper;
    private final UserSettingMapper settingMapper;
    private final TaskCategoryMapper categoryMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthServiceImpl(
            SysUserMapper userMapper,
            UserSettingMapper settingMapper,
            TaskCategoryMapper categoryMapper,
            PasswordEncoder passwordEncoder,
            JwtUtil jwtUtil) {
        this.userMapper = userMapper;
        this.settingMapper = settingMapper;
        this.categoryMapper = categoryMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    @Override
    @Transactional
    public RegisterVO register(RegisterRequest request) {
        String username = request.getUsername();
        Long existing = userMapper.selectCount(
                Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username));
        if (existing != null && existing > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "用户名已存在");
        }

        String nickname = request.getNickname();
        if (nickname == null || nickname.isBlank()) {
            nickname = username;
        }

        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setNickname(nickname);
        user.setRole(DEFAULT_ROLE);
        user.setStatus(NORMAL_STATUS);
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.CONFLICT, "用户名已存在");
        }

        createDefaultSetting(user.getId());
        createDefaultCategories(user.getId());
        return new RegisterVO(user.getId(), user.getUsername(), user.getNickname(), user.getRole());
    }

    @Override
    public LoginVO login(LoginRequest request) {
        SysUser user = userMapper.selectOne(
                Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, request.getUsername()));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
        }
        if (!Integer.valueOf(NORMAL_STATUS).equals(user.getStatus())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "账号已被禁用，请联系管理员");
        }

        String token = jwtUtil.generateToken(user.getId(), user.getRole());
        LoginUserVO loginUser = new LoginUserVO(
                user.getId(), user.getUsername(), user.getNickname(), user.getAvatar(), user.getRole());
        return new LoginVO(token, loginUser);
    }

    private void createDefaultSetting(Long userId) {
        UserSetting setting = new UserSetting();
        setting.setUserId(userId);
        setting.setReminderEnabled(1);
        setting.setTodayReminderEnabled(1);
        setting.setDueSoonReminderEnabled(1);
        setting.setOverdueReminderEnabled(1);
        setting.setDefaultTaskView("LIST");
        settingMapper.insert(setting);
    }

    private void createDefaultCategories(Long userId) {
        for (int index = 0; index < DEFAULT_CATEGORY_NAMES.length; index++) {
            TaskCategory category = new TaskCategory();
            category.setUserId(userId);
            category.setName(DEFAULT_CATEGORY_NAMES[index]);
            category.setColor(DEFAULT_CATEGORY_COLORS[index]);
            category.setSortOrder(index + 1);
            categoryMapper.insert(category);
        }
    }
}
