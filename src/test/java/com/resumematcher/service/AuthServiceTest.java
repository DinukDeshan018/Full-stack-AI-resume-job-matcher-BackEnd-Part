package com.resumematcher.service;

import com.resumematcher.dto.AuthResponse;
import com.resumematcher.dto.LoginRequest;
import com.resumematcher.dto.RegisterRequest;
import com.resumematcher.entity.Role;
import com.resumematcher.entity.User;
import com.resumematcher.exception.ApiException;
import com.resumematcher.repository.UserRepository;
import com.resumematcher.security.CustomUserDetailsService;
import com.resumematcher.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private JwtUtil jwtUtil;
    @Mock private CustomUserDetailsService userDetailsService;

    @InjectMocks
    private AuthService authService;

    private RegisterRequest registerRequest;

    @BeforeEach
    void setUp() {
        registerRequest = new RegisterRequest();
        registerRequest.setFullName("Dinuk Deshan");
        registerRequest.setEmail("dinuk@example.com");
        registerRequest.setPassword("securePass123");
    }

    @Test
    @DisplayName("Registering with an email that already exists should throw a 409 conflict")
    void registerWithExistingEmailThrowsConflict() {
        when(userRepository.existsByEmail("dinuk@example.com")).thenReturn(true);

        ApiException ex = assertThrows(ApiException.class, () -> authService.register(registerRequest));
        assertTrue(ex.getMessage().toLowerCase().contains("already exists"));

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("The very first user to register should automatically become ADMIN")
    void firstRegisteredUserBecomesAdmin() {
        when(userRepository.existsByEmail(any())).thenReturn(false);
        when(userRepository.count()).thenReturn(0L);
        when(passwordEncoder.encode("securePass123")).thenReturn("encoded-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserDetails userDetails = org.springframework.security.core.userdetails.User.builder()
                .username("dinuk@example.com")
                .password("encoded-password")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();
        when(userDetailsService.loadUserByUsername("dinuk@example.com")).thenReturn(userDetails);
        when(jwtUtil.generateToken(userDetails)).thenReturn("fake-jwt-token");

        AuthResponse response = authService.register(registerRequest);

        assertEquals("ADMIN", response.getRole());
        assertEquals("fake-jwt-token", response.getToken());
        assertEquals("dinuk@example.com", response.getEmail());
    }

    @Test
    @DisplayName("The second and later users to register should be plain USER role")
    void subsequentRegisteredUsersAreNotAdmin() {
        when(userRepository.existsByEmail(any())).thenReturn(false);
        when(userRepository.count()).thenReturn(1L); // someone already registered
        when(passwordEncoder.encode(any())).thenReturn("encoded-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserDetails userDetails = org.springframework.security.core.userdetails.User.builder()
                .username("dinuk@example.com")
                .password("encoded-password")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        when(userDetailsService.loadUserByUsername(any())).thenReturn(userDetails);
        when(jwtUtil.generateToken(any())).thenReturn("fake-jwt-token");

        AuthResponse response = authService.register(registerRequest);

        assertEquals("USER", response.getRole());
    }

    @Test
    @DisplayName("Logging in with valid credentials returns a token and user details")
    void loginWithValidCredentialsReturnsToken() {
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setEmail("dinuk@example.com");
        loginRequest.setPassword("securePass123");

        User existingUser = User.builder()
                .id(1L)
                .fullName("Dinuk Deshan")
                .email("dinuk@example.com")
                .password("encoded-password")
                .role(Role.USER)
                .build();

        when(userRepository.findByEmail("dinuk@example.com")).thenReturn(Optional.of(existingUser));

        UserDetails userDetails = org.springframework.security.core.userdetails.User.builder()
                .username("dinuk@example.com")
                .password("encoded-password")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        when(userDetailsService.loadUserByUsername("dinuk@example.com")).thenReturn(userDetails);
        when(jwtUtil.generateToken(userDetails)).thenReturn("fake-jwt-token");

        AuthResponse response = authService.login(loginRequest);

        assertEquals("fake-jwt-token", response.getToken());
        assertEquals("Dinuk Deshan", response.getFullName());
        verify(authenticationManager, times(1)).authenticate(any());
    }
}
