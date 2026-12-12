package com.kisannexus.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Set;

/**
 * Extracts and validates Bearer JWT tokens on incoming requests.
 * Enforces strict isolation of PRE_AUTH tokens so they can only be used on POST /api/auth/role/select.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String ROLE_SELECT_PATH = "/api/auth/role/select";
    private static final String REFRESH_PATH = "/api/auth/refresh";
    private static final String LOGOUT_PATH = "/api/auth/logout";

    private final JwtService jwtService;
    private final AuthorityResolver authorityResolver;
    private final ActiveSessionPrincipalChecker principalChecker;
    private final RestAuthenticationEntryPoint authenticationEntryPoint;
    private final RestAccessDeniedHandler accessDeniedHandler;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            AuthorityResolver authorityResolver,
            ActiveSessionPrincipalChecker principalChecker,
            RestAuthenticationEntryPoint authenticationEntryPoint,
            RestAccessDeniedHandler accessDeniedHandler
    ) {
        this.jwtService = jwtService;
        this.authorityResolver = authorityResolver;
        this.principalChecker = principalChecker;
        this.authenticationEntryPoint = authenticationEntryPoint;
        this.accessDeniedHandler = accessDeniedHandler;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return "POST".equalsIgnoreCase(request.getMethod())
                && REFRESH_PATH.equals(resolveRequestPath(request));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        boolean isLogoutRequest = "POST".equalsIgnoreCase(request.getMethod())
                && LOGOUT_PATH.equals(resolveRequestPath(request));

        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            SecurityContextHolder.clearContext();
            if (isLogoutRequest) {
                filterChain.doFilter(request, response);
                return;
            }
            authenticationEntryPoint.commence(
                    request,
                    response,
                    new JwtAuthenticationException("Malformed Authorization header")
            );
            return;
        }

        try {
            AuthenticatedPrincipal principal = jwtService.parseAndValidate(token);

            if (isLogoutRequest) {
                if (principal.tokenType() == JwtTokenType.ACCESS) {
                    setSecurityContext(principal, request);
                } else {
                    SecurityContextHolder.clearContext();
                }
                filterChain.doFilter(request, response);
                return;
            }

            boolean isRoleSelectRequest = "POST".equalsIgnoreCase(request.getMethod())
                    && ROLE_SELECT_PATH.equals(resolveRequestPath(request));

            if (principal.tokenType() == JwtTokenType.PRE_AUTH && !isRoleSelectRequest) {
                SecurityContextHolder.clearContext();
                authenticationEntryPoint.commence(
                        request,
                        response,
                        new InsufficientAuthenticationException("PRE_AUTH token cannot access protected APIs")
                );
                return;
            }

            if (principal.tokenType() == JwtTokenType.ACCESS && isRoleSelectRequest) {
                SecurityContextHolder.clearContext();
                authenticationEntryPoint.commence(
                        request,
                        response,
                        new InsufficientAuthenticationException("Role selection requires a PRE_AUTH token")
                );
                return;
            }

            if (principal.tokenType() == JwtTokenType.ACCESS) {
                ActiveSessionPrincipalChecker.AccountValidationResult state =
                        principalChecker.validateAccessPrincipal(
                                principal.userId(),
                                principal.roleAccountId(),
                                principal.activeRole(),
                                principal.tokenVersion()
                        );
                if (state == ActiveSessionPrincipalChecker.AccountValidationResult.INVALID) {
                    SecurityContextHolder.clearContext();
                    authenticationEntryPoint.commence(
                            request,
                            response,
                            new JwtAuthenticationException("Invalid authenticated principal state")
                    );
                    return;
                }
                if (state == ActiveSessionPrincipalChecker.AccountValidationResult.INACTIVE) {
                    SecurityContextHolder.clearContext();
                    accessDeniedHandler.handle(
                            request,
                            response,
                            new AccessDeniedException("User identity or role account is inactive")
                    );
                    return;
                }

                Set<String> serverAuthorities = authorityResolver.resolveAuthorities(principal.activeRole());
                if (serverAuthorities.isEmpty()) {
                    SecurityContextHolder.clearContext();
                    accessDeniedHandler.handle(
                            request,
                            response,
                            new AccessDeniedException("Active role has no permitted authorities")
                    );
                    return;
                }

                AuthenticatedPrincipal trustedPrincipal = new AuthenticatedPrincipal(
                        principal.userId(),
                        principal.roleAccountId(),
                        principal.activeRole(),
                        JwtTokenType.ACCESS,
                        serverAuthorities,
                        principal.tokenVersion()
                );
                setSecurityContext(trustedPrincipal, request);
            } else {
                setSecurityContext(principal, request);
            }

            filterChain.doFilter(request, response);
        } catch (JwtAuthenticationException ex) {
            SecurityContextHolder.clearContext();
            if (isLogoutRequest) {
                filterChain.doFilter(request, response);
                return;
            }
            authenticationEntryPoint.commence(request, response, ex);
        }
    }

    private void setSecurityContext(AuthenticatedPrincipal principal, HttpServletRequest request) {
        List<SimpleGrantedAuthority> grantedAuthorities = principal.authorities().stream()
                .map(SimpleGrantedAuthority::new)
                .toList();

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(principal, null, grantedAuthorities);
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private String resolveRequestPath(HttpServletRequest request) {
        String servletPath = request.getServletPath();
        if (servletPath != null && !servletPath.isEmpty()) {
            return servletPath;
        }
        return request.getRequestURI();
    }
}
