package com.example.ecommerce.service;

import com.example.ecommerce.dto.LoginRequest;
import com.example.ecommerce.dto.LoginResponse;
import com.example.ecommerce.dto.RegisterRequest;
import com.example.ecommerce.dto.RegisterResponse;
import com.example.ecommerce.entity.Role;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.repository.RoleRepository;
import com.example.ecommerce.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityManager;

import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final EntityManager entityManager;
    private final JwtService jwtService;

    public AuthService(
        UserRepository userRepository,
        RoleRepository roleRepository,
        PasswordEncoder passwordEncoder,
        EntityManager entityManager,
        JwtService jwtService
    ){
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.entityManager = entityManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request){

        String email = request.email().trim().toLowerCase();

        if(userRepository.existsByEmail(email)){
            throw new IllegalArgumentException(
                    "Email already registered"
            );
        }

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow(()-> new IllegalStateException(
                        "CUSTOMER role not found"
                ));

        String hashedPassword =
                passwordEncoder.encode(request.password());

        User user = new User(
                request.name().trim(),
                email,
                hashedPassword
        );

        user.addRole(customerRole);

        User savedUser = userRepository.saveAndFlush(user);

        entityManager.refresh(savedUser);

        return new RegisterResponse(
                savedUser.getId(),
                savedUser.getName(),
                savedUser.getEmail(),
                Set.of("CUSTOMER"),
                savedUser.getCreatedAt()

        );

    }

   @Transactional
    public LoginResponse login(LoginRequest request){

        String email = request.email().trim().toLowerCase();

        User user = userRepository.findByEmail(email)
                .orElseThrow(()  ->
                        new IllegalArgumentException("Invalid email or password"));

        boolean passwordMatches = passwordEncoder.matches(
                request.password(),
                user.getPassword()

        );

        if(!passwordMatches){
            throw new IllegalArgumentException("Invalid email or password");

        }

        Set<String>roles = user.getRoles()
                .stream()
                .map(Role::getName)
                .collect(Collectors.toSet());

        String accessToken = jwtService.generateToken(
                user.getId(),
                user.getEmail(),
                roles
        );

        return new LoginResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                roles,
                accessToken,
                "Bearer"
        );


   }
}
