package org.csu.mypetstore.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.csu.mypetstore.service.AdminAuthService;
import org.csu.mypetstore.session.LoginSession;
import org.csu.mypetstore.session.LoginUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 管理端登录与退出。登录成功后重建会话，避免会话固定攻击。
 */
@Controller
public class AuthController {

private final AdminAuthService adminAuthService;

public AuthController(AdminAuthService adminAuthService) {
    this.adminAuthService = adminAuthService;
}

@GetMapping("/")
public String index(HttpSession session) {
    return LoginSession.get(session) != null && LoginSession.get(session).isAdmin()
           ? "redirect:/main" : "redirect:/signon";
}

@GetMapping("/signon")
public String signonPage(@RequestParam(required = false) String returnUrl,
                         @RequestParam(required = false) String error,
                         Model model) {
    model.addAttribute("returnUrl", safeReturnUrl(returnUrl));
    model.addAttribute("error", error != null);
    model.addAttribute("errorMessage", AdminAuthService.ERROR_MESSAGE);
    return "login";
}

@PostMapping("/signon")
public String signon(@RequestParam(required = false) String username,
                     @RequestParam(required = false) String password,
                     @RequestParam(required = false) String returnUrl,
                     HttpServletRequest request,
                     Model model) {
    LoginUser user = adminAuthService.authenticate(username, password);
    if (user == null) {
        model.addAttribute("error", true);
        model.addAttribute("errorMessage", AdminAuthService.ERROR_MESSAGE);
        model.addAttribute("returnUrl", safeReturnUrl(returnUrl));
        model.addAttribute("username", username);
        return "login";
    }
    
    // 换一个新会话（防会话固定）：旧会话作废，身份写进新会话
    HttpSession old = request.getSession(false);
    if (old != null)
        old.invalidate();
    LoginSession.set(request.getSession(true), user);
    return "redirect:" + safeReturnUrl(returnUrl);
}

@PostMapping("/signout")
public String signout(HttpSession session) {
    session.invalidate();
    return "redirect:/signon";
}

/**
 * 只允许站内相对路径，防止登录后被跳到外部地址。
 */
private String safeReturnUrl(String raw) {
    if (raw == null || raw.isBlank())
        return "/main";
    String value = raw.trim();
    if (!value.startsWith("/") || value.startsWith("//"))
        return "/main";
    return value;
}

}
