package org.csu.mypetstore.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.csu.mypetstore.session.LoginSession;
import org.csu.mypetstore.session.LoginUser;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * 管理端访问检查：必须是已登录的 ADMIN。
 * 普通用户（CUSTOMER）即使密码正确也不能进后台——身份在登录时就已限定。
 */
@Component
public class AdminInterceptor implements HandlerInterceptor {

@Override
public boolean preHandle(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
                         @NonNull Object handler) throws IOException {
    LoginUser user = LoginSession.get(request.getSession(false));
    if (user != null && user.isAdmin())
        return true;
    
    String target = request.getRequestURI();
    if ("GET".equalsIgnoreCase(request.getMethod()))
        response.sendRedirect("/signon?returnUrl=" + URLEncoder.encode(target, StandardCharsets.UTF_8));
    else
        response.sendRedirect("/signon");
    return false;
}

}
