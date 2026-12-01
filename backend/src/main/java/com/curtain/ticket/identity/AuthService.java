package com.curtain.ticket.identity;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.curtain.ticket.admin.CinemaAdminMapper;
import com.curtain.ticket.catalog.Cinema;
import com.curtain.ticket.catalog.CinemaMapper;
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
    private final CinemaMapper cinemaMapper;
    private final CinemaAdminMapper cinemaAdminMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final boolean demoLoginEnabled;

    public AuthService(
            UserMapper userMapper,
            CinemaMapper cinemaMapper,
            CinemaAdminMapper cinemaAdminMapper,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            @Value("${app.demo-login.enabled:false}") boolean demoLoginEnabled) {
        this.userMapper = userMapper;
        this.cinemaMapper = cinemaMapper;
        this.cinemaAdminMapper = cinemaAdminMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.demoLoginEnabled = demoLoginEnabled;
    }

    @Transactional
    public LoginResult register(
            String phone, String password, String nickname, String accountType, Long cinemaId) {
        AppUser existing = userMapper.selectOne(
                Wrappers.<AppUser>lambdaQuery().eq(AppUser::getPhone, phone));
        if (existing != null) {
            throw BusinessException.conflict("PHONE_ALREADY_EXISTS", "该手机号已注册");
        }
        String normalizedAccountType = accountType == null || accountType.isBlank()
                ? "USER"
                : accountType.trim();
        boolean cinemaAdmin = "CINEMA_ADMIN".equals(normalizedAccountType);
        if (!cinemaAdmin && !"USER".equals(normalizedAccountType)) {
            throw BusinessException.badRequest("ACCOUNT_TYPE_INVALID", "账号类型不正确");
        }
        if (cinemaAdmin) {
            if (cinemaId == null) {
                throw BusinessException.badRequest("CINEMA_REQUIRED", "请选择要运营的影院");
            }
            Cinema cinema = cinemaMapper.selectById(cinemaId);
            if (cinema == null || !"ACTIVE".equals(cinema.status())) {
                throw BusinessException.notFound("CINEMA_NOT_FOUND", "影院不存在或已停用");
            }
            Integer claimed = cinemaAdminMapper.countForCinema(cinemaId);
            if (claimed != null && claimed > 0) {
                throw BusinessException.conflict(
                        "CINEMA_ALREADY_CLAIMED", "该影院已有运营账号，请联系平台处理");
            }
        }
        AppUser user = new AppUser(null, phone, passwordEncoder.encode(password), nickname, "ACTIVE");
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException ex) {
            throw BusinessException.conflict("PHONE_ALREADY_EXISTS", "该手机号已注册");
        }
        String role = cinemaAdmin ? "CINEMA_ADMIN" : "USER";
        if (userMapper.addRole(user.id(), role) != 1) {
            throw new IllegalStateException(role + " role is missing from the role table");
        }
        if (cinemaAdmin) {
            try {
                cinemaAdminMapper.bindCinema(user.id(), cinemaId);
            } catch (DuplicateKeyException ex) {
                throw BusinessException.conflict(
                        "CINEMA_ALREADY_CLAIMED", "该影院刚刚被其他运营账号绑定");
            }
        }
        return issue(user, List.of(role));
    }

    public List<RegisterCinemaView> registerCinemas() {
        return cinemaAdminMapper.findActiveCinemas().stream()
                .map(cinema -> new RegisterCinemaView(
                        cinema.id(), cinema.cityCode(), cinema.name(), cinema.address(),
                        cinemaAdminMapper.countForCinema(cinema.id()) > 0))
                .toList();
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
    public LoginResult demoLogin(String phone) {
        if (!demoLoginEnabled) {
            throw BusinessException.notFound("DEMO_LOGIN_DISABLED", "演示登录未启用");
        }
        if (!DEMO_USER_PHONE.equals(phone) && !DEMO_ADMIN_PHONE.equals(phone)) {
            throw BusinessException.badRequest("INVALID_DEMO_ACCOUNT", "该账号不是演示账号");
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

    static final String DEMO_USER_PHONE = "13800000001";
    static final String DEMO_ADMIN_PHONE = "13800000002";

    public record LoginResult(String token, UserView user) {
    }

    public record UserView(Long id, String phone, String nickname, List<String> roles) {
    }

    public record RegisterCinemaView(
            Long id,
            String cityCode,
            String name,
            String address,
            boolean claimed) {
    }
}

