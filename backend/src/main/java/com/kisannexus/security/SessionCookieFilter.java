package com.kisannexus.security;

import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.i18n.LanguageSupport;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class SessionCookieFilter extends OncePerRequestFilter {

    private final SessionTokenService sessionTokenService;
    private final UserRepository userRepository;

    public SessionCookieFilter(SessionTokenService sessionTokenService, UserRepository userRepository) {
        this.sessionTokenService = sessionTokenService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = LanguageSupport.extractCookieValue(request, LanguageSupport.SESSION_COOKIE_NAME);
            SessionTokenService.SessionClaims claims = sessionTokenService.parseAndValidate(token);

            if (claims != null && claims.role() != null) {
                User user = userRepository.findById(claims.userId()).orElse(null);
                if (user != null && user.getIdentityStatus() == IdentityStatus.ACTIVE) {
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                    user.getId(),
                                    null,
                                    List.of(new SimpleGrantedAuthority("ROLE_" + claims.role().name()))
                            );
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
        }

        filterChain.doFilter(request, response);
    }
}
