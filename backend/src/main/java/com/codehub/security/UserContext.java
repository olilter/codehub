package com.codehub.security;

public class UserContext {
    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    public record LoginUser(Long userId, String username) {}

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    public static Long userId() {
        LoginUser u = HOLDER.get();
        return u == null ? null : u.userId();
    }

    public static String username() {
        LoginUser u = HOLDER.get();
        return u == null ? null : u.username();
    }

    public static void clear() {
        HOLDER.remove();
    }
}