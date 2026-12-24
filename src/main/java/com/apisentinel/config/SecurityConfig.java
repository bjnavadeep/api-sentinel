package com.apisentinel.config;

import com.apisentinel.repository.AccountRepository;
import com.apisentinel.service.AccountService;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import org.springframework.boot.web.servlet.ServletListenerRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.http.HttpStatus;

@Configuration
public class SecurityConfig {
    @Bean PasswordEncoder passwords() { return new BCryptPasswordEncoder(12); }

    @Bean UserDetailsService users(AccountRepository accounts) {
        return email -> accounts.findByEmail(AccountService.normalize(email))
            .map(a->new WorkspaceUser(a.id,a.name,a.email,a.passwordHash))
            .orElseThrow(()->new UsernameNotFoundException("Invalid credentials"));
    }

    @Bean SecurityFilterChain security(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth->auth
                .requestMatchers("/login.html","/auth.css","/auth.js","/styles.css","/error").permitAll()
                .requestMatchers(HttpMethod.GET, "/google95978c4f03a1de45.html").permitAll()
                .requestMatchers(HttpMethod.GET,"/api/auth/csrf","/api/auth/config").permitAll()
                .requestMatchers(HttpMethod.POST,"/api/auth/register","/login").permitAll()
                .anyRequest().authenticated())
            // Session CSRF protection stays enabled, including login/registration/logout.
            .formLogin(form->form.loginPage("/login.html").loginProcessingUrl("/login")
                .usernameParameter("email").passwordParameter("password")
                .successHandler((req,res,authentication)->{res.setContentType("application/json");res.getWriter().write("{\"message\":\"Signed in\"}");})
                .failureHandler((req,res,ex)->{res.setStatus(401);res.setContentType("application/json");res.getWriter().write("{\"message\":\"Invalid email or password\"}");}))
            .exceptionHandling(ex->ex.defaultAuthenticationEntryPointFor(
                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                PathPatternRequestMatcher.withDefaults().matcher("/api/**"))
                .defaultAuthenticationEntryPointFor(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),PathPatternRequestMatcher.withDefaults().matcher("/ws/**"))
                .defaultAuthenticationEntryPointFor(new LoginUrlAuthenticationEntryPoint("/login.html"),AnyRequestMatcher.INSTANCE))
            .logout(out->out.logoutUrl("/logout").invalidateHttpSession(true).deleteCookies("JSESSIONID")
                .logoutSuccessHandler((req,res,authentication)->{res.setContentType("application/json");res.getWriter().write("{\"message\":\"Signed out\"}");}))
            .sessionManagement(session->session.sessionFixation(fixation->fixation.changeSessionId()))
            .headers(headers -> headers
                .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; connect-src 'self' ws: wss:; object-src 'none'; base-uri 'none'; form-action 'self'; frame-ancestors 'none'"))
                .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER)))
            .addFilterBefore(new RequestRateLimit(), UsernamePasswordAuthenticationFilter.class)
            .requestCache(cache->cache.disable());
        return http.build();
    }

    @Bean ServletListenerRegistrationBean<HttpSessionListener> socketCleanup(LiveUpdates updates) {
        return new ServletListenerRegistrationBean<>(new HttpSessionListener() {
            @Override public void sessionDestroyed(HttpSessionEvent event) {
                updates.closeHttpSession(event.getSession().getId());
            }
        });
    }
}
