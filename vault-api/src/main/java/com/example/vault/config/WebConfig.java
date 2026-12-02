package com.example.vault.config;

import com.example.vault.web.AuthInterceptor;
import com.example.vault.web.CsrfInterceptor;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** The "web" beans: REST controllers, JSON conversion (automatic, Jackson is on the classpath) and interceptors. */
@Configuration
@EnableWebMvc
@ComponentScan("com.example.vault.web")
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 1st: CSRF header check (and token creation) for every API call.
        registry.addInterceptor(new CsrfInterceptor()).addPathPatterns("/api/**");
        // 2nd: every API call except these three needs a logged-in session.
        registry.addInterceptor(new AuthInterceptor()).addPathPatterns("/api/**")
                .excludePathPatterns("/api/auth/status", "/api/auth/setup", "/api/auth/login");
    }
}
