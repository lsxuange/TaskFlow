package com.taskflow.service;

import com.taskflow.dto.LoginRequest;
import com.taskflow.dto.RegisterRequest;
import com.taskflow.vo.LoginVO;
import com.taskflow.vo.RegisterVO;

public interface AuthService {

    RegisterVO register(RegisterRequest request);

    LoginVO login(LoginRequest request);
}
