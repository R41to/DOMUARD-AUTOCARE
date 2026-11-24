package com.iacademy.pms.controller;

import com.iacademy.pms.response.UserResponse;
import com.iacademy.pms.service.AdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "11. Admin users", description = "Owner-only: manage who can use the system")
@RestController
@RequestMapping("/api/admin/users")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @Operation(summary = "List users", description = "Retrieve a list of all users in the system")
    @ResponseStatus(HttpStatus.OK)
    @GetMapping
    public List<UserResponse> getAllUsers() {
        return adminService.getAllUsers();
    }

    @Operation(summary = "Promote user to admin", description = "Promote user to admin role")
    @ResponseStatus(HttpStatus.OK)
    @PutMapping("/{userId}/role/admin")
    public UserResponse promoteToAdmin(@PathVariable @Min(1) long userId) {
        return adminService.promoteToAdmin(userId);
    }

    @Operation(summary = "Give a registered user staff access to the shop data", description = "New registrations have no access to customers, vehicles or appointments until an admin grants staff access.")
    @ResponseStatus(HttpStatus.OK)
    @PutMapping("/{userId}/role/staff")
    public UserResponse grantStaff(@PathVariable @Min(1) long userId) {
        return adminService.grantStaff(userId);
    }

    @Operation(summary = "Delete a non-admin user", description = "Delete a non-admin user from the system")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @DeleteMapping("/{userId}")
    public void deleteUser(@PathVariable @Min(1) long userId) {
        adminService.deleteNonAdminUser(userId);
    }

}
