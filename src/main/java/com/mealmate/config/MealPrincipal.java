package com.mealmate.config;
import com.mealmate.service.UserAccount;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import java.util.List;
public record MealPrincipal(UserAccount account) implements UserDetails {
    @Override public String getUsername(){return account.email();}
    @Override public String getPassword(){return "";}
    @Override public List<SimpleGrantedAuthority> getAuthorities(){return List.of(new SimpleGrantedAuthority(account.admin()?"ROLE_ADMIN":"ROLE_USER"));}
}
