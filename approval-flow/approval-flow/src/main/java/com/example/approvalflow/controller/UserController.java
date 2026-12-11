package com.example.approvalflow.controller;

import com.example.approvalflow.common.ApiResponse;
import com.example.approvalflow.dto.ActiveStatusDto;
import com.example.approvalflow.dto.UserResponseDto;
import com.example.approvalflow.service.UserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public ApiResponse<List<UserResponseDto>> list() {
        return ApiResponse.success("Users fetched", userService.findAll());
    }

    @GetMapping("/{id}")
    public ApiResponse<UserResponseDto> get(@PathVariable String id) {
        return ApiResponse.success("User fetched", userService.findById(id));
    }

    @PatchMapping("/{id}/active")
    public ApiResponse<UserResponseDto> setActive(@PathVariable String id,
                                                  @Valid @RequestBody ActiveStatusDto dto) {
        String msg = dto.active() ? "User activated" : "User deactivated";
        return ApiResponse.success(msg, userService.setActive(id, dto.active()));
    }
}
