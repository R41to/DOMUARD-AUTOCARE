package com.iacademy.pms.service;

import com.iacademy.pms.request.ProfileUpdateRequest;
import com.iacademy.pms.response.UserResponse;
public interface UserService {
    UserResponse getUserInfo();
    UserResponse updateProfile(ProfileUpdateRequest request);
}
