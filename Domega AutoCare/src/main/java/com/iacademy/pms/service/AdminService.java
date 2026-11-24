package com.iacademy.pms.service;

import com.iacademy.pms.response.UserResponse;

import java.util.List;

public interface AdminService {
    List<UserResponse> getAllUsers();
    UserResponse promoteToAdmin(long userId);
    UserResponse grantStaff(long userId);
    void deleteNonAdminUser(long userId);
}
