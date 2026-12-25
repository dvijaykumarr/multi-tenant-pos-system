package com.tap.configuration;

import com.tap.modal.User;
import com.tap.repository.UserRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Slf4j
public class JwtValidator extends OncePerRequestFilter {

    private static final String AUTH_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtProvider jwtProvider;
    private final UserRepository userRepository;

    public JwtValidator(JwtProvider jwtProvider, UserRepository userRepository) {
        this.jwtProvider = jwtProvider;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String header = request.getHeader(AUTH_HEADER);

        if (header != null && header.startsWith(BEARER_PREFIX)) {
            String token = header.substring(BEARER_PREFIX.length()).trim();
            try {
                Claims claims = jwtProvider.parseClaims(token);
                String email = claims.get("email", String.class);

                if (email != null) {
                    User user = userRepository.findByEmail(email);
                    if (user == null || Boolean.FALSE.equals(user.getEnabled())) {
                        SecurityContextHolder.clearContext();
                        log.debug("Rejected JWT for missing or disabled user: {}", email);
                    } else {
                        String roleAuthority = user.getRole() != null
                                ? user.getRole().name()
                                : claims.get("authorities", String.class);
                        List<GrantedAuthority> auths = AuthorityUtils
                                .commaSeparatedStringToAuthorityList(roleAuthority == null ? "" : roleAuthority);

                        Authentication auth = new UsernamePasswordAuthenticationToken(email, null, auths);
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    }
                }
            } catch (JwtException | IllegalArgumentException e) {
                SecurityContextHolder.clearContext();
                log.debug("Rejected JWT: {}", e.getMessage());
            }
        }

        filterChain.doFilter(request, response);
    }
}
