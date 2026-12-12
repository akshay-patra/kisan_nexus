package com.kisannexus.authentication;

import com.kisannexus.authentication.dto.AddRoleRequest;
import com.kisannexus.authentication.dto.RegisterRequest;
import com.kisannexus.authentication.dto.RegistrationResponse;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class RegistrationController {

    private final RegistrationService registrationService;

    public RegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @PostMapping("/register")
    public ResponseEntity<RegistrationResponse> register(
            @Valid @RequestBody RegisterRequest request) {

        RegistrationResponse response = registrationService.register(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/users/{userId}/roles")
    @PreAuthorize("hasAuthority('admin:users:manage')")
    public ResponseEntity<RegistrationResponse> addRole(
            @PathVariable Long userId,
            @Valid @RequestBody AddRoleRequest request) {
        RegistrationResponse response = registrationService.addRole(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
