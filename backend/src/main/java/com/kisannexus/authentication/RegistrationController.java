package com.kisannexus.authentication;

import com.kisannexus.authentication.dto.AddRoleRequest;
import com.kisannexus.authentication.dto.RegisterRequest;
import com.kisannexus.authentication.dto.RegistrationResponse;
// Commented by agent, reason: RegistrationService now returns RegistrationResponse directly for multi-role creation
// import com.kisannexus.users.User;
// End commented by agent
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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

// Commented by agent, reason: Delegated full RegistrationResponse construction to RegistrationService
//         User user = registrationService.register(request);
// 
//         RegistrationResponse response = new RegistrationResponse(
//                 user.getId(),
//                 user.getFullName(),
//                 user.getMobileNumber(),
//                 user.getEmail(),
//                 user.getRole(),
//                 "Registration successful"
//         );
// End commented by agent

        RegistrationResponse response = registrationService.register(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/users/{userId}/roles")
    public ResponseEntity<RegistrationResponse> addRole(
            @PathVariable Long userId,
            @Valid @RequestBody AddRoleRequest request) {

        RegistrationResponse response = registrationService.addRole(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
