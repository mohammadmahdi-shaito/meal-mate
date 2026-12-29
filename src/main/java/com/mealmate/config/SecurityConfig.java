package com.mealmate.config;
import com.mealmate.service.Accounts;
import org.springframework.context.annotation.*;
import org.springframework.security.authentication.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.http.HttpStatus;
@Configuration
public class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder(10);}
    @Bean AuthenticationProvider authenticationProvider(Accounts accounts){
        return new AuthenticationProvider(){
            @Override public Authentication authenticate(Authentication auth){
                var account=accounts.authenticate(auth.getName(),String.valueOf(auth.getCredentials()));
                if(account==null)throw new BadCredentialsException("Incorrect e-mail or password.");
                var principal=new MealPrincipal(account);
                return UsernamePasswordAuthenticationToken.authenticated(principal,null,principal.getAuthorities());
            }
            @Override public boolean supports(Class<?> type){return UsernamePasswordAuthenticationToken.class.isAssignableFrom(type);}
        };
    }
    @Bean SecurityFilterChain chain(HttpSecurity http,AuthenticationProvider provider) throws Exception{
        http.authenticationProvider(provider)
            .headers(h->h.contentSecurityPolicy(c->c.policyDirectives(
                "default-src 'self'; img-src 'self' data:; style-src 'self' 'unsafe-inline'; script-src 'self'; object-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'")))
            .csrf(csrf -> csrf.ignoringRequestMatchers(new AntPathRequestMatcher("/internal/ai/tools","POST")))
            .authorizeHttpRequests(a->a.requestMatchers(org.springframework.http.HttpMethod.POST,"/internal/ai/tools").permitAll()
                .requestMatchers("/","/login","/register","/style.css","/app.js","/favicon.ico","/error").permitAll()
                .requestMatchers("/admin","/api/admin/**").hasRole("ADMIN").anyRequest().authenticated())
            .formLogin(f->f.loginPage("/login").loginProcessingUrl("/login").usernameParameter("email")
                .defaultSuccessUrl("/pantry",true).failureUrl("/login?error").permitAll())
            .logout(l->l.logoutUrl("/logout").logoutSuccessUrl("/login?logout").invalidateHttpSession(true).deleteCookies("JSESSIONID"))
            .exceptionHandling(e->e.defaultAuthenticationEntryPointFor(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),new AntPathRequestMatcher("/api/**")));
        // CSRF protection stays on, including authenticated JSON endpoints.
        return http.build();
    }
}
