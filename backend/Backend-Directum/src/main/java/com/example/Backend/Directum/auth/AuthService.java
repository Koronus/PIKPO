package com.example.Backend.Directum.auth;

import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.common.security.JwtService;
import com.example.Backend.Directum.common.security.SecurityUtils;
import com.example.Backend.Directum.user.domain.AppUser;
import com.example.Backend.Directum.user.repository.AppUserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AuthService {

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(AppUserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public AuthDtos.LoginResponse login(AuthDtos.LoginRequest request) {
        AppUser user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED,
                        "INVALID_CREDENTIALS", "Неверный email или пароль"));
        if (!user.isActive() || user.getPasswordHash() == null
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED,
                    "INVALID_CREDENTIALS", "Неверный email или пароль");
        }
        AuthenticatedUser principal = new AuthenticatedUser(user.getId(), user.getEmail(), user.getRole());
        String token = jwtService.generate(principal);
        return new AuthDtos.LoginResponse(
                token,
                "Bearer",
                jwtService.getAccessTokenMinutes(),
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getRole()
        );
    }

    public AuthDtos.MeResponse me() {
        AuthenticatedUser principal = SecurityUtils.currentUser()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED,
                        "UNAUTHORIZED", "Требуется авторизация"));
        AppUser user = userRepository.findById(principal.id())
                .orElseThrow(() -> ApiException.notFound("Пользователь не найден"));
        return new AuthDtos.MeResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole());
    }
}
