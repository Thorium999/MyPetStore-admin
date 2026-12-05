package org.csu.mypetstore.controller;

import jakarta.servlet.http.HttpSession;
import org.csu.mypetstore.security.CsrfToken;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * 所有页面都能拿到的公共数据：CSRF 令牌与当前管理员。
 */
@ControllerAdvice
public class GlobalModelAdvice {

@ModelAttribute("csrfToken")
public String csrfToken(HttpSession session) {
    return CsrfToken.current(session);
}

}
