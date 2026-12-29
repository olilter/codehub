package com.codehub.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.codehub.common.BizException;
import com.codehub.entity.User;
import com.codehub.mapper.UserMapper;
import com.codehub.security.JwtUtil;
import com.codehub.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    private static final Pattern USERNAME = Pattern.compile("^[a-zA-Z][a-zA-Z0-9_-]{2,29}$");
    /** 用户不存在时也执行一次 BCrypt 比对，抹平响应时间避免用户名探测 */
    private static final String DUMMY_HASH = "$2a$10$7EqJtq98hPqEX7fNZaFWoOaW4/1z3y5GMYwTa6R4TcOJ0jnLpVWt2";

    public Map<String, Object> register(String username, String password, String nickname, String email) {
        if (!USERNAME.matcher(username).matches()) {
            throw new BizException(400, "用户名需以字母开头，3-30位字母/数字/下划线/中划线");
        }
        if (password == null || password.length() < 8 || password.length() > 64) {
            throw new BizException(400, "密码长度需为8-64位");
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setNickname(nickname == null || nickname.isBlank() ? username : nickname.trim());
        user.setEmail(email);
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException e) {
            // 并发注册同名：唯一键兜底，不依赖先查后插
            throw new BizException(400, "该用户名不可用，请更换");
        }
        return loginResult(user);
    }

    public Map<String, Object> login(String username, String password) {
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getUsername, username));
        if (user == null) {
            passwordEncoder.matches(password == null ? "" : password, DUMMY_HASH);
            throw new BizException(400, "用户名或密码错误");
        }
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new BizException(400, "用户名或密码错误");
        }
        return loginResult(user);
    }

    public Map<String, Object> me() {
        User user = userMapper.selectById(UserContext.userId());
        if (user == null) {
            throw new BizException(401, "用户不存在");
        }
        Map<String, Object> m = new java.util.HashMap<>(userInfo(user));
        m.put("email", user.getEmail() == null ? "" : user.getEmail());
        return m;
    }

    public User getById(Long id) {
        return userMapper.selectById(id);
    }

    /** 对外用户信息（安全版）：用户已删除时返回占位，避免 PR/Issue 载荷空指针 */
    public Map<String, Object> userInfoById(Long userId) {
        User user = userId == null ? null : userMapper.selectById(userId);
        if (user == null) {
            return Map.of("id", userId == null ? 0L : userId,
                    "username", "(已注销用户)", "nickname", "(已注销用户)");
        }
        return userInfo(user);
    }

    /** Git HTTP Basic 认证使用 */
    public User authenticate(String username, String password) {
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getUsername, username));
        if (user == null || !passwordEncoder.matches(password, user.getPassword())) {
            return null;
        }
        return user;
    }

    private Map<String, Object> loginResult(User user) {
        return Map.of("token", jwtUtil.generate(user.getId(), user.getUsername()), "user", userInfo(user));
    }

    /** 对外用户信息（PR/Issue/成员等公开载荷）：不含邮箱等私密字段 */
    public Map<String, Object> userInfo(User user) {
        return Map.of("id", user.getId(), "username", user.getUsername(),
                "nickname", user.getNickname());
    }
}