package com.example.project.config;

import com.example.project.account.service.AccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class ApiConfiguration implements WebMvcConfigurer {
    @Bean
    ApplicationRunner bootstrapAdmin(AccountService accounts,
                                     @Value("${pewfect.admin.email:}") String email,
                                     @Value("${pewfect.admin.password:}") String password) {
        return args -> accounts.initializeAdmin(email, password);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        Set<String> readMethods = Set.of("GET", "HEAD", "OPTIONS");
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                response.setHeader("Cache-Control", "no-store");
                if (!readMethods.contains(request.getMethod()) && !"1".equals(request.getHeader("X-Pewfect-Request"))) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "คำขอไม่ถูกต้อง");
                }
                return true;
            }
        }).addPathPatterns("/api/account/**", "/api/help/**", "/api/admin/**")
          .excludePathPatterns("/api/admin/payments", "/api/admin/payments/**");
    }
}
