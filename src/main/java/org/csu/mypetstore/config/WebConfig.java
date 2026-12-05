package org.csu.mypetstore.config;

import org.csu.mypetstore.interceptor.AdminInterceptor;
import org.csu.mypetstore.interceptor.CsrfInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 先校验 CSRF（所有写操作），再校验管理员身份。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

private final CsrfInterceptor csrfInterceptor;
private final AdminInterceptor adminInterceptor;

public WebConfig(CsrfInterceptor csrfInterceptor, AdminInterceptor adminInterceptor) {
    this.csrfInterceptor = csrfInterceptor;
    this.adminInterceptor = adminInterceptor;
}

@Override
public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(csrfInterceptor).addPathPatterns("/**");
    registry.addInterceptor(adminInterceptor)
            .addPathPatterns("/main", "/categories", "/categories/**", "/products", "/products/**",
                             "/orders", "/orders/**")
            .excludePathPatterns("/signon", "/signout", "/", "/error");
}

}
