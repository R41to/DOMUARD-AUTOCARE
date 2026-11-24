package com.iacademy.pms.service;

import java.util.ArrayList;
import java.util.List;
import com.iacademy.pms.entity.Authority;
import com.iacademy.pms.entity.User;
import com.iacademy.pms.repository.UserRepository;
import com.iacademy.pms.response.UserResponse;
import com.iacademy.pms.util.ResponseMapper;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * User administration. Roles:
 * ROLE_USER = registered, no access to shop data yet; ROLE_STAFF = shop staff; ROLE_ADMIN = owner/manager.
 */
@Service
@PreAuthorize("hasRole('ADMIN')")
public class AdminServiceImpl implements AdminService {
    private final UserRepository userRepository;
    public AdminServiceImpl(UserRepository userRepository) { this.userRepository = userRepository; }

    @Override @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        List<UserResponse> result = new ArrayList<>();
        for (User user : userRepository.findAll()) result.add(ResponseMapper.user(user));
        return result;
    }

    @Override @Transactional
    public UserResponse promoteToAdmin(long userId) {
        return addRole(requireUser(userId), "ROLE_ADMIN", "User is already an admin");
    }

    @Override @Transactional
    public UserResponse grantStaff(long userId) {
        User user = requireUser(userId);
        if (has(user, "ROLE_ADMIN")) throw new ResponseStatusException(HttpStatus.CONFLICT, "Admins already have staff access");
        return addRole(user, "ROLE_STAFF", "User is already staff");
    }

    @Override @Transactional
    public void deleteNonAdminUser(long userId) {
        User user = requireUser(userId);
        if (has(user, "ROLE_ADMIN"))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Admin accounts cannot be deleted");
        userRepository.delete(user);
    }

    private UserResponse addRole(User user, String role, String alreadyMessage) {
        if (has(user, role)) throw new ResponseStatusException(HttpStatus.CONFLICT, alreadyMessage);
        List<Authority> roles = new ArrayList<>(user.getAuthorities().stream()
                .map(a -> new Authority(a.getAuthority())).toList());
        roles.add(new Authority(role));
        user.setAuthorities(roles);
        user.invalidateTokens(); // old tokens stop working; the user logs in again
        return ResponseMapper.user(userRepository.save(user));
    }

    private User requireUser(long id) {
        return userRepository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private boolean has(User user, String role) {
        for (var authority : user.getAuthorities()) {
            if (authority.getAuthority().equals(role)) return true;
        }
        return false;
    }
}
