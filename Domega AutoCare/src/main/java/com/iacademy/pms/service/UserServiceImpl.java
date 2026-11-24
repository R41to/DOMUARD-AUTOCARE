package com.iacademy.pms.service;

import com.iacademy.pms.entity.User;
import com.iacademy.pms.repository.UserRepository;
import com.iacademy.pms.request.ProfileUpdateRequest;
import com.iacademy.pms.response.UserResponse;
import com.iacademy.pms.util.FindAuthenticatedUser;
import com.iacademy.pms.util.ResponseMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserServiceImpl implements UserService {
    private final UserRepository userRepository;
    private final FindAuthenticatedUser currentUser;
    public UserServiceImpl(UserRepository userRepository, FindAuthenticatedUser currentUser) {
        this.userRepository = userRepository; this.currentUser = currentUser;
    }
    @Override @Transactional(readOnly = true)
    public UserResponse getUserInfo() {
        User user = currentUser.getAuthenticatedUser();
        return ResponseMapper.user(user);
    }
    @Override @Transactional
    public UserResponse updateProfile(ProfileUpdateRequest request) {
        // Only the names can change here, never the email, password or roles.
        User user = currentUser.getAuthenticatedUser();
        user.setFirstName(request.getFirstName().trim());
        user.setLastName(request.getLastName().trim());
        return ResponseMapper.user(userRepository.save(user));
    }
}
