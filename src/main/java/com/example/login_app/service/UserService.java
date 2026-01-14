package com.example.login_app.service;

import com.example.login_app.entity.User;
import com.example.login_app.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class UserService {
    @Autowired
    private EmailService emailService;
    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // Get all users
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    // Get user by ID
    public Optional<User> getUserById(Long id) {
        return userRepository.findById(id);
    }

    // Get user by email
    public Optional<User> getUserByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    // Create a new user
    public User createUser(User user) {
        return userRepository.save(user);
    }

    // Update an existing user
    @Transactional
    public Optional<User> updateUser(Long id, User userDetails) {
        return userRepository.findById(id).map(user -> {
            user.setUsername(userDetails.getUsername());
            user.setEmail(userDetails.getEmail());
            user.setPassword(userDetails.getPassword()); // update password if needed
            user.setRole(userDetails.getRole()); // update role if needed
            return userRepository.save(user);
        });
    }

    // Delete a user
    @Transactional
    public boolean deleteUser(Long id) {
        if (userRepository.existsById(id)) {
            userRepository.deleteById(id);
            return true;
        }
        return false;
    }
    // Login check karne ke liye method
    public User authenticate(String email, String password) {
        Optional<User> userOpt = userRepository.findByEmail(email);

        // Agar user mil gaya aur password match ho gaya
        if (userOpt.isPresent() && userOpt.get().getPassword().equals(password)) {
            return userOpt.get();
        }
        return null; // Login fail hone par null bhejega
    }

    public void createPasswordResetToken(User user) {
        // 1. Ek unique token banayein
        String token = UUID.randomUUID().toString();

        // 2. Database mein save karein (Ek nayi Table ya Column 'reset_token' mein)
        user.setResetToken(token);
        userRepository.save(user);

        // 3. Email link banayein (Port sirf ek baar aayega)
        String resetLink = "http://192.168.1.15:8089/auth/reset-password?token=" + token;
        // 4. Email bhejne ka function call karein
        emailService.sendEmail(user.getEmail(), "Password Reset Link", "Link par click karein: " + resetLink);
    }
}
