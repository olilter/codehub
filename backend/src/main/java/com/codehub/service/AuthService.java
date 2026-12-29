package com.codehub.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.codehub.common.BizException;
import com.codehub.entity.User;
import com.codehub.mapper.UserMapper;
import com.codehub.security.JwtUtil;
import com.codehub.security.UserContext;
import lombok.RequiredArgsConstructor;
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

    public Map<String, Object> register(String username, String password, String nickname, String email) {
        if (!USERNAME.matcher(username).matches()) {
            throw new BizException(400, "用户名需以字母开头，3-30位字母/数字/下划线/中划线");
        }
        if (password == null || password.length() < 8 || password.length() > 64) {
            throw new BizException(400, "密码长度需为8-64位");
        }
        if (userMapper.selectCount(Wrappers.<User>lambdaQuery().eq(User::getUsername, username)) > 0) {
            throw new BizException(400, "该用户名不可用，请更换");
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setNickname(nickname == null || nickname.isBlank() ? username : nickname.trim());
        user.setEmail(email);
        userMapper.insert(user);
        return loginResult(user);
    }

    public Map<String, Object> login(String username, String password) {
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getUsername, username));
        if (user == null || !passwordEncoder.matches(password, user.getPassword())) {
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