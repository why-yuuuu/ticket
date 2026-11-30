package com.curtain.ticket.security;

import com.curtain.ticket.common.api.BusinessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class CurrentUser {

    private CurrentUser() {
    }

    public static long id() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof Long id)) {
            throw BusinessException.forbidden("UNAUTHORIZED", "请先登录");
        }
        return id;
    }
}

