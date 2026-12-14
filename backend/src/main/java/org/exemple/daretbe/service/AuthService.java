package org.exemple.daretbe.service;

import org.exemple.daretbe.dto.auth.AuthResponse;
import org.exemple.daretbe.dto.auth.LoginRequest;
import org.exemple.daretbe.dto.auth.RegisterRequest;

public interface AuthService {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);
}
