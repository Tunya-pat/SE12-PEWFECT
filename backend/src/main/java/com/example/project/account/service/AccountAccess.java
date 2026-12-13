package com.example.project.account.service;

import com.example.project.account.model.User;
import com.example.project.account.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class AccountAccess {
    private static final String IDENTITY = AccountAccess.class.getName();
    private final UserRepository users;

    public AccountAccess(UserRepository users) {
        this.users = users;
    }

    public User requireUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute(IDENTITY) instanceof Identity identity) {
            User user = users.findById(identity.id()).orElse(null);
            if (isActive(user) && Objects.equals(identity.passwordHash(), user.passwordHash()) &&
                    Objects.equals(identity.authVersion(), user.authVersion())) return user;
            session.invalidate();
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "กรุณาเข้าสู่ระบบอีกครั้ง");
    }

    public User requireAdmin(HttpServletRequest request) {
        User user = requireUser(request);
        if (!role(user).equals("admin")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "บัญชีนี้ไม่มีสิทธิ์ผู้ดูแลระบบ");
        }
        return user;
    }

    public void signIn(HttpServletRequest request, User user) {
        HttpSession previous = request.getSession(false);
        if (previous != null) previous.invalidate();
        request.getSession().setAttribute(IDENTITY, new Identity(user.id(), user.passwordHash(), user.authVersion()));
    }

    public static boolean isActive(User user) {
        return user != null && "ACTIVE".equalsIgnoreCase(user.status());
    }

    public static String role(User user) {
        List<String> roles = user.roles() == null ? List.of() : user.roles().stream()
                .filter(Objects::nonNull).map(value -> value.toUpperCase(Locale.ROOT)).toList();
        if (roles.stream().anyMatch(List.of("ADMIN", "SUPER_ADMIN", "SUPERADMIN")::contains)) return "admin";
        if (roles.stream().anyMatch(List.of("SHOP", "SHOP_OWNER", "MERCHANT", "OWNER")::contains)) return "shop";
        if (roles.contains("SUPPORT_STAFF")) return "staff";
        return "customer";
    }

    private record Identity(String id, String passwordHash, String authVersion) {}
}
