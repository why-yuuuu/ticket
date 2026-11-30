package com.curtain.ticket.identity;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.curtain.ticket.common.api.BusinessException;
import com.curtain.ticket.security.JwtService;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final String demoCredential;

    public AuthService(
            UserMapper userMapper,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            @Value("${app.demo.credential:}") String demoCredential) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.demoCredential = demoCredential;
    }

    @Transactional
    public LoginResult register(String phone, String password, String nickname) {
        AppUser existing = userMapper.selectOne(
                Wrappers.<AppUser>lambdaQuery().eq(AppUser::getPhone, phone));
        if (existing != null) {
            throw BusinessException.conflict("PHONE_ALREADY_EXISTS", "该手机号已注册");
        }
        AppUser user = new AppUser(null, phone, passwordEncoder.encode(password), nickname, "ACTIVE");
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException ex) {
            throw BusinessException.conflict("PHONE_ALREADY_EXISTS", "该手机号已注册");
        }
        if (userMapper.addRole(user.id(), "USER") != 1) {
            throw new IllegalStateException("USER role is missing from the role table");
        }
        return issue(user, List.of("USER"));
    }

    @Transactional(readOnly = true)
    public LoginResult login(String phone, String password) {
        AppUser user = userMapper.selectOne(
                Wrappers.<AppUser>lambdaQuery().eq(AppUser::getPhone, phone));
        if (user == null || !passwordEncoder.matches(password, user.passwordHash())) {
            throw BusinessException.badRequest("INVALID_CREDENTIALS", "手机号或密码错误");
        }
        if (!"ACTIVE".equals(user.status())) {
            throw BusinessException.forbidden("USER_DISABLED", "账号已被停用");
        }
        return issue(user, userMapper.findRoleCodes(user.id()));
    }

    @Transactional(readOnly = true)
    public LoginResult demoLogin(String phone, String password) {
        if (demoCredential.isBlank()
                || !java.security.MessageDigest.isEqual(
                        password.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                        demoCredential.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
            throw BusinessException.badRequest("INVALID_DEMO_CREDENTIAL", "演示凭据无效");
        }
        AppUser user = userMapper.selectOne(
                Wrappers.<AppUser>lambdaQuery().eq(AppUser::getPhone, phone));
        if (user == null || !"ACTIVE".equals(user.status())) {
            throw BusinessException.badRequest("INVALID_DEMO_ACCOUNT", "演示账号不可用");
        }
        return issue(user, userMapper.findRoleCodes(user.id()));
    }

    public UserView me(long userId) {
        AppUser user = userMapper.selectById(userId);
        if (user == null) {
            throw BusinessException.notFound("USER_NOT_FOUND", "用户不存在");
        }
        return new UserView(user.id(), user.phone(), user.nickname(), userMapper.findRoleCodes(userId));
    }

    private LoginResult issue(AppUser user, List<String> roles) {
        String token = jwtService.issue(user.id(), user.phone(), roles);
        return new LoginResult(token, new UserView(user.id(), user.phone(), user.nickname(), roles));
    }

    public record LoginResult(String token, UserView user) {
    }

    public record UserView(Long id, String phone, String nickname, List<String> roles) {
    }
}

