package org.csu.mypetstore.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.csu.mypetstore.entity.User;
import org.csu.mypetstore.mapper.UserMapper;
import org.csu.mypetstore.session.LoginUser;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * 管理端登录：只接受启用的 ADMIN。
 * 失败一律给同一句话，不透露"账号存在但不是管理员"这类信息。
 */
@Service
public class AdminAuthService {

public static final String ERROR_MESSAGE = "账号或密码错误，或账号没有管理权限";

private final UserMapper userMapper;
private final PasswordEncoder passwordEncoder;

public AdminAuthService(UserMapper userMapper, PasswordEncoder passwordEncoder) {
    this.userMapper = userMapper;
    this.passwordEncoder = passwordEncoder;
}

/**
 * 会话里的管理员是否仍然有效：状态与角色都回库里核对。
 * 管理员被停用或降权后，旧会话里的身份立刻失效（PRD 2.3）。
 */
public boolean isActiveAdmin(Long userId) {
    User user = userId == null ? null : userMapper.selectById(userId);
    return user != null
            && "ENABLED".equals(user.getStatus())
            && LoginUser.ROLE_ADMIN.equals(user.getRole());
}

/**
 * 成功返回 LoginUser，失败返回 null。
 */
public LoginUser authenticate(String username, String rawPassword) {
    if (username == null || username.isBlank() || rawPassword == null || rawPassword.isEmpty())
        return null;
    
    Optional<User> found = Optional.ofNullable(userMapper.selectOne(
            Wrappers.<User>lambdaQuery().eq(User::getUsername, username.trim())));
    if (found.isEmpty())
        return null;
    
    User user = found.get();
    if (!passwordEncoder.matches(rawPassword, user.getPasswordHash()))
        return null;
    if (!"ENABLED".equals(user.getStatus()))
        return null;
    if (!LoginUser.ROLE_ADMIN.equals(user.getRole()))
        return null;
    
    return LoginUser.from(user);
}

}
