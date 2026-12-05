package org.csu.mypetstore.controller;

import org.csu.mypetstore.security.CsrfToken;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 管理端访问控制：未登录跳登录页，CUSTOMER 登不进来，ADMIN 正常进入。
 */
@SpringBootTest
@AutoConfigureMockMvc
class AdminAccessTest {

private static final String CSRF = "test-token";

@Autowired
private MockMvc mockMvc;

@Test
void protectedPagesRedirectToSignon() throws Exception {
    mockMvc.perform(get("/main"))
           .andExpect(status().is3xxRedirection())
           .andExpect(redirectedUrl("/signon?returnUrl=%2Fmain"));
    mockMvc.perform(get("/products")).andExpect(status().is3xxRedirection());
    mockMvc.perform(get("/orders")).andExpect(status().is3xxRedirection());
}

@Test
void customerCannotLogin() throws Exception {
    mockMvc.perform(post("/signon").param("_csrf", CSRF).session(tokenSession())
                                   .param("username", "alice")
                                   .param("password", "PetStore123!"))
           .andExpect(status().isOk())
           .andExpect(content().string(containsString("没有管理权限")));
}

@Test
void adminCanLogin() throws Exception {
    mockMvc.perform(post("/signon").param("_csrf", CSRF).session(tokenSession())
                                   .param("username", "admin")
                                   .param("password", "PetStore123!"))
           .andExpect(status().is3xxRedirection())
           .andExpect(redirectedUrl("/main"));
}

@Test
void wrongPasswordIsRejected() throws Exception {
    mockMvc.perform(post("/signon").param("_csrf", CSRF).session(tokenSession())
                                   .param("username", "admin")
                                   .param("password", "wrong"))
           .andExpect(status().isOk())
           .andExpect(content().string(containsString("没有管理权限")));
}

@Test
void signonPageHasToken() throws Exception {
    mockMvc.perform(get("/signon"))
           .andExpect(status().isOk())
           .andExpect(content().string(containsString("name=\"_csrf\"")));
}

private MockHttpSession tokenSession() {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(CsrfToken.SESSION_KEY, CSRF);
    return session;
}

}
