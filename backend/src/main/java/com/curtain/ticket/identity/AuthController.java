package com.curtain.ticket.identity;

import com.curtain.ticket.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class AuthController {

    private final AuthService authService;
    private final boolean demoLoginEnabled;

    public AuthController(
            AuthService authService,
            @Value("${app.demo-login.enabled:false}") boolean demoLoginEnabled) {
        this.authService = authService;
        this.demoLoginEnabled = demoLoginEnabled;
    }

    @PostMapping("/auth/register")
    public AuthService.LoginResult register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request.phone(), request.password(), request.nickname());
    }

    @PostMapping("/auth/login")
    public AuthService.LoginResult login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request.phone(), request.password());
    }

    @PostMapping("/auth/demo-login")
    public AuthService.LoginResult demoLogin(@Valid @RequestBody DemoLoginRequest request) {
        if (!demoLoginEnabled) {
            throw com.curtain.ticket.common.api.BusinessException.notFound(
                    "DEMO_LOGIN_DISABLED", "演示登录未启用");
        }
        return authService.demoLogin(request.phone(), request.password());
    }

    @GetMapping("/me")
    public AuthService.UserView me() {
        return authService.me(CurrentUser.id());
    }

    @GetMapping("/auth/capabilities")
    public AuthCapabilities capabilities() {
        return new AuthCapabilities(demoLoginEnabled);
    }

    public record AuthCapabilities(boolean demoLoginEnabled) {
    }

    public record RegisterRequest(
            @NotBlank(message = "手机号不能为空")
            @Pattern(regexp = "^1\\d{10}$", message = "手机号格式不正确")
            String phone,
            @NotBlank(message = "密码不能为空")
            @Size(min = 8, max = 72, message = "密码长度需为 8-72 位")
            String password,
            @NotBlank(message = "昵称不能为空")
            @Size(max = 30, message = "昵称最多 30 个字符")
            String nickname) {
    }

    public record LoginRequest(
            @NotBlank(message = "手机号不能为空") String phone,
            @NotBlank(message = "密码不能为空") String password) {
    }

    public record DemoLoginRequest(
            @NotBlank(message = "手机号不能为空") String phone,
            @NotBlank(message = "演示密码不能为空") String password) {
    }
}

