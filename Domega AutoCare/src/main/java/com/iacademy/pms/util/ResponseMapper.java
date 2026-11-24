package com.iacademy.pms.util;

import com.iacademy.pms.entity.Authority;
import com.iacademy.pms.entity.User;
import com.iacademy.pms.response.UserResponse;

// PROVIDED: response DTOs deliberately exclude passwords and entity relationships.
public final class ResponseMapper {
    private ResponseMapper() {}
    public static UserResponse user(User user) {
        return new UserResponse(user.getId(), user.getFirstName() + " " + user.getLastName(), user.getEmail(),
                user.getAuthorities().stream().map(a -> new Authority(a.getAuthority())).toList());
    }
}
