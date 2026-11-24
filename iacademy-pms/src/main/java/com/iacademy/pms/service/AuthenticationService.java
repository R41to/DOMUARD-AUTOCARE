package com.iacademy.pms.service;

import com.iacademy.pms.request.AuthenticationRequest;
import com.iacademy.pms.request.RegisterRequest;
import com.iacademy.pms.response.AuthenticationResponse;

public interface AuthenticationService {
    void register(RegisterRequest input);
    AuthenticationResponse login(AuthenticationRequest request);
}
