package com.mimebd.wgms.service;

import com.mimebd.wgms.dto.LoginRequest;
import com.mimebd.wgms.dto.LoginResponse;
import com.mimebd.wgms.repository.AgentRepository;
import com.mimebd.wgms.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final AgentRepository agentRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    
    public LoginResponse login(LoginRequest request) {
        var agent = agentRepository.findByUsername(request.getUsername())
            .orElseThrow(() -> new RuntimeException("Invalid credentials"));
        
        if (!passwordEncoder.matches(request.getPassword(), agent.getPasswordHash())) {
            throw new RuntimeException("Invalid credentials");
        }
        
        String token = jwtUtil.generateToken(agent.getUsername(), agent.getRole());
        return new LoginResponse(token, agent.getUsername(), agent.getName(), agent.getRole());
    }
}
