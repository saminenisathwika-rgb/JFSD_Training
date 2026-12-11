package com.example.approvalflow.service;

import com.example.approvalflow.dto.UserResponseDto;
import com.example.approvalflow.exception.BadRequestException;
import com.example.approvalflow.exception.ResourceNotFoundException;
import com.example.approvalflow.model.User;
import com.example.approvalflow.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public List<UserResponseDto> findAll() {
        return userRepository.findAll().stream().map(UserResponseDto::from).toList();
    }

    public UserResponseDto findById(String id) {
        return UserResponseDto.from(getUser(id));
    }

    public UserResponseDto setActive(String id, boolean active) {
        User user = getUser(id);
        user.setActive(active);
        user.setUpdatedAt(Instant.now());
        return UserResponseDto.from(userRepository.save(user));
    }

    // ---------- helpers used by RequestService ----------

    public User getUser(String id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    /** @param label used in messages, e.g. "Creator" -> "Creator not found" / "Creator is inactive" */
    public User getActiveUser(String id, String label) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(label + " not found"));
        if (!user.isActive()) {
            throw new BadRequestException(label + " is inactive");
        }
        return user;
    }

    public void adjustActiveRequestCount(User user, int delta) {
        user.setActiveRequestCount(Math.max(0, user.getActiveRequestCount() + delta));
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
    }
}
