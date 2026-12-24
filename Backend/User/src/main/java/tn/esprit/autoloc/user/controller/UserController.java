package tn.esprit.autoloc.user.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.autoloc.user.dto.SellerReputationDto;
import tn.esprit.autoloc.user.dto.UserDashboardDto;
import tn.esprit.autoloc.user.dto.UserDto;
import tn.esprit.autoloc.user.entity.User;
import tn.esprit.autoloc.user.service.UserService;
import tn.esprit.autoloc.user.service.UserWorkflowService;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@Tag(name = "User Management", description = "User CRUD operations")
public class UserController {

    private final UserService userService;
    private final UserWorkflowService userWorkflowService;

    public UserController(UserService userService, UserWorkflowService userWorkflowService) {
        this.userService = userService;
        this.userWorkflowService = userWorkflowService;
    }

    @GetMapping
    @Operation(summary = "Get all users")
    public ResponseEntity<List<User>> getAllUsers() {
        return ResponseEntity.ok(userService.getAllUsers());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get user by ID (Long)")
    public ResponseEntity<User> getUserById(@PathVariable Long id) {
        return ResponseEntity.ok(userService.getUserById(id));
    }

    @GetMapping("/uuid/{uuid}")
    @Operation(summary = "Get user by UUID")
    public ResponseEntity<User> getUserByUuid(@PathVariable String uuid) {
        return userService.getUserByUuid(uuid)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @Operation(summary = "Create a new user")
    public ResponseEntity<User> createUser(@RequestBody User user) {
        User createdUser = userService.createUser(user);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdUser);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an existing user")
    public ResponseEntity<User> updateUser(@PathVariable Long id, @RequestBody User user) {
        return ResponseEntity.ok(userService.updateUser(id, user));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a user")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/dashboard")
    @Operation(summary = "Get user dashboard with vehicles, orders, and listings")
    public ResponseEntity<UserDashboardDto> getUserDashboard(@PathVariable Long id) {
        return ResponseEntity.ok(userWorkflowService.getUserDashboard(id));
    }

    @GetMapping("/uuid/{uuid}/dashboard")
    @Operation(summary = "Get user dashboard by UUID")
    public ResponseEntity<UserDashboardDto> getUserDashboardByUuid(@PathVariable String uuid) {
        return userService.getUserByUuid(uuid)
                .map(user -> ResponseEntity.ok(userWorkflowService.getUserDashboard(user.getId())))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/reputation")
    @Operation(summary = "Get seller reputation score")
    public ResponseEntity<SellerReputationDto> getSellerReputation(@PathVariable Long id) {
        return ResponseEntity.ok(userWorkflowService.getSellerReputation(id));
    }

    @GetMapping("/uuid/{uuid}/reputation")
    @Operation(summary = "Get seller reputation score by UUID")
    public ResponseEntity<SellerReputationDto> getSellerReputationByUuid(@PathVariable String uuid) {
        return userService.getUserByUuid(uuid)
                .map(user -> ResponseEntity.ok(userWorkflowService.getSellerReputation(user.getId())))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/suspend")
    @Operation(summary = "Suspend a user")
    public ResponseEntity<Void> suspendUser(@PathVariable Long id, @RequestBody SuspensionRequest request) {
        userWorkflowService.suspendUser(id, request.reason());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/uuid/{uuid}/suspend")
    @Operation(summary = "Suspend a user by UUID")
    public ResponseEntity<Void> suspendUserByUuid(@PathVariable String uuid, @RequestBody SuspensionRequest request) {
        return userService.getUserByUuid(uuid)
                .map(user -> {
                    userWorkflowService.suspendUser(user.getId(), request.reason());
                    return ResponseEntity.noContent().<Void>build();
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/activate")
    @Operation(summary = "Activate a suspended user")
    public ResponseEntity<Void> activateUser(@PathVariable Long id) {
        userWorkflowService.activateUser(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/uuid/{uuid}/activate")
    @Operation(summary = "Activate a suspended user by UUID")
    public ResponseEntity<Void> activateUserByUuid(@PathVariable String uuid) {
        return userService.getUserByUuid(uuid)
                .map(user -> {
                    userWorkflowService.activateUser(user.getId());
                    return ResponseEntity.noContent().<Void>build();
                })
                .orElse(ResponseEntity.notFound().build());
    }

    public record SuspensionRequest(String reason) {
    }
}
