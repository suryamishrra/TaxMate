package taxmate_backend.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import taxmate_backend.config.JwtService;
import taxmate_backend.dto.AuthDtos.*;
import taxmate_backend.entity.AppUser;
import taxmate_backend.repository.UserRepository;

@Service
public class UserService {

    final UserRepository users;
    final PasswordEncoder passwords;
    final JwtService jwt;

    public UserService(
            UserRepository u,
            PasswordEncoder p,
            JwtService j
    ) {
        users = u;
        passwords = p;
        jwt = j;
    }

    public AuthResponse register(RegisterRequest r) {

        if (users.findByEmail(r.email().toLowerCase()).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email is already registered"
            );
        }

        AppUser u = users.save(
                new AppUser(
                        r.email(),
                        passwords.encode(r.password()),
                        r.fullName()
                )
        );

        return response(u);
    }

    public AuthResponse login(LoginRequest r) {

        AppUser u = users.findByEmail(
                r.email().toLowerCase()
        ).orElseThrow(() ->
                new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Invalid email or password"
                )
        );

        if (!passwords.matches(
                r.password(),
                u.getPasswordHash()
        )) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid email or password"
            );
        }

        return response(u);
    }

    private AuthResponse response(AppUser u) {

        return new AuthResponse(
                jwt.create(u.getEmail()),
                u.getId(),
                u.getEmail()
        );
    }

    public AppUser current(String email) {

        return users.findByEmail(email)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "User not found"
                        )
                );
    }
}