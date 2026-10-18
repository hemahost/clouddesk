package com.clouddesk.auth;

import java.util.Locale;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

import com.clouddesk.organization.OrganizationService;
import com.clouddesk.user.UserResponse;
import com.clouddesk.user.UserService;
import com.clouddesk.user.UpdateUserRequest;

@Service
public class AuthService {

    private final PasswordEncoder passwordEncoder;
    private final UserService userService;
    private final AuthenticationManager authenticationManager;
    private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
    private final SecurityContextRepository securityContextRepository;
    private final OrganizationService organizationService;
    private final SecurityContextHolderStrategy securityContextHolderStrategy =
            SecurityContextHolder.getContextHolderStrategy();
    private final SecurityContextLogoutHandler logoutHandler = new SecurityContextLogoutHandler();

    public AuthService(
            PasswordEncoder passwordEncoder,
            UserService userService,
            AuthenticationManager authenticationManager,
            SessionAuthenticationStrategy sessionAuthenticationStrategy,
            SecurityContextRepository securityContextRepository,
            OrganizationService organizationService) {
        this.passwordEncoder = passwordEncoder;
        this.userService = userService;
        this.authenticationManager = authenticationManager;
        this.sessionAuthenticationStrategy = sessionAuthenticationStrategy;
        this.securityContextRepository = securityContextRepository;
        this.organizationService = organizationService;
    }

    public UserResponse register(RegisterRequest request) {
        String passwordHash = passwordEncoder.encode(request.password());
        return userService.registerUser(request.name(), request.email(), passwordHash);
    }

    public AuthenticatedUserResponse login(
            LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        Authentication authenticationRequest = UsernamePasswordAuthenticationToken.unauthenticated(
                normalizedEmail,
                request.password());
        Authentication authentication = authenticationManager.authenticate(authenticationRequest);

        sessionAuthenticationStrategy.onAuthentication(authentication, httpRequest, httpResponse);

        SecurityContext context = securityContextHolderStrategy.createEmptyContext();
        context.setAuthentication(authentication);
        securityContextHolderStrategy.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        return AuthenticatedUserResponse.from((CloudDeskUserPrincipal) authentication.getPrincipal());
    }

    public UserResponse updateCurrentUser(
            Long id,
            UpdateUserRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        UserResponse updated = userService.updateUser(id, request);
        CloudDeskUserPrincipal currentPrincipal = (CloudDeskUserPrincipal) authentication.getPrincipal();
        CloudDeskUserPrincipal updatedPrincipal = currentPrincipal.withProfile(
                request.name().trim(),
                request.email().trim().toLowerCase(Locale.ROOT));
        UsernamePasswordAuthenticationToken refreshedAuthentication =
                UsernamePasswordAuthenticationToken.authenticated(
                        updatedPrincipal,
                        null,
                        authentication.getAuthorities());

        SecurityContext context = securityContextHolderStrategy.createEmptyContext();
        context.setAuthentication(refreshedAuthentication);
        securityContextHolderStrategy.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);
        return updated;
    }

    public void deleteCurrentUser(
            Long id,
            Authentication authentication,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        organizationService.assertUserCanDeleteAccount(id);
        userService.deleteUser(id);
        logoutHandler.logout(httpRequest, httpResponse, authentication);
    }
}
