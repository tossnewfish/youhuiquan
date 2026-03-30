package com.youhuiquan.security;

import com.youhuiquan.common.BusinessException;
import org.springframework.security.core.Authentication;

public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static UserPrincipal principal(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal userPrincipal)) {
            throw new BusinessException(401, "Unauthorized");
        }
        return userPrincipal;
    }

    public static boolean isAdmin(UserPrincipal principal) {
        return "ADMIN".equals(principal.getRole());
    }
}
