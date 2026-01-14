package com.example.login_app.controller;

import com.example.login_app.entity.User;
import com.example.login_app.repository.UserRepository;
import com.example.login_app.security.GoogleJwtVerifier;
import com.example.login_app.service.EmailService;
import com.example.login_app.service.UserService; // Import add kiya
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Controller
@RequestMapping("/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final UserService userService; // ✅ 1. Variable declare kiya

    @Autowired
    public AuthController(UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          EmailService emailService,
                          UserService userService) { // ✅ 2. Constructor mein inject kiya
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.userService = userService;
    }



    // ================= FORGOT PASSWORD =================
    @GetMapping("/forgot-password")
    public String showForgotPasswordPage() {
        return "forgot-password";
    }

    @PostMapping("/forgot-password")
    public String processForgotPassword(@RequestParam("email") String email, Model model) {
        // ✅ 3. UserService ka sahi method call kiya
        Optional<User> userOpt = userService.getUserByEmail(email);

        if (userOpt.isPresent()) {
            userService.createPasswordResetToken(userOpt.get());
            model.addAttribute("success", "Password reset link has been sent to your email!");
        } else {
            model.addAttribute("error", "Email not found in our records.");
        }

        return "forgot-password";
    }

    // ================= LOGIN =================
    @GetMapping("/login")
    public String loginPage(@RequestParam(required = false) String error,
                            @RequestParam(required = false) String logout,
                            @RequestParam(required = false) String success,
                            Model model) {

        if (error != null) model.addAttribute("error", "Invalid email or password!");
        if (logout != null) model.addAttribute("success", "Logged out successfully!");
        if (success != null) model.addAttribute("success", "Registration successful!");

        return "login";
    }

    // ================= REGISTER =================
    @GetMapping("/register")
    public String registerPage() {
        return "register";
    }

    @PostMapping("/register")
    public String registerUser(@RequestParam String username,
                               @RequestParam String email,
                               @RequestParam String password,
                               @RequestParam String confirmPassword,
                               Model model) {

        if (!password.equals(confirmPassword)) {
            model.addAttribute("error", "Passwords do not match!");
            return "register";
        }

        if (userRepository.findByEmail(email).isPresent()) {
            model.addAttribute("error", "Email already exists!");
            return "register";
        }

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(password));
        user.setRole("USER");
        userRepository.save(user);

        try {
            // Subject aur Body ko thoda behtar format kiya hai
            String subject = "🚀 Welcome to StudySmart Pro - Let's Get Started!";

            String body = "Hi " + username + ",\n\n" +
                    "Welcome to the community! 🎉\n" +
                    "Your account has been created successfully. We're excited to help you " +
                    "on your learning journey.\n\n" +
                    "Happy Studying,\n" +
                    "Team StudySmart Pro";

            emailService.sendEmail(email, subject, body);

        } catch (Exception e) {
            // Sirf print karne ke bajaye error log karna behtar practice hai
            System.err.println("❌ Email Error: " + e.getMessage());
        }

        return "redirect:/auth/login?success=true";
    }

    // ================= GOOGLE CALLBACK =================
    @PostMapping("/google/callback")
    public String googleCallback(@RequestParam("credential") String credential,
                                 HttpServletRequest request) {

        String email = GoogleJwtVerifier.verify(credential);
        if (email == null) {
            return "redirect:/auth/login?error=true";
        }

        User user = userRepository.findByEmail(email).orElseGet(() -> {
            User u = new User();
            u.setEmail(email);
            u.setUsername(email.split("@")[0]);
            u.setPassword(passwordEncoder.encode("GOOGLE_LOGIN"));
            u.setRole("USER");
            u.setOauthProvider("GOOGLE");
            return userRepository.save(u);
        });

        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(
                        user.getEmail(),
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole()))
                );

        auth.setDetails(new WebAuthenticationDetails(request));

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);

        HttpSession session = request.getSession(true);
        session.setAttribute("SPRING_SECURITY_CONTEXT", context);

        return "redirect:/dashboard";
    }

    // ================= CURRENT USER API =================
    @GetMapping("/me")
    @ResponseBody
    public Map<String, Object> currentUser(Authentication authentication) {

        if (authentication == null) {
            throw new RuntimeException("User not authenticated");
        }

        User user = userRepository
                .findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));

        Map<String, Object> res = new HashMap<>();
        res.put("id", user.getId());
        res.put("username", user.getUsername());
        res.put("email", user.getEmail());

        return res;
    }
    // 1. Reset Page dikhane ke liye (Jab user link pe click karega)
    @GetMapping("/reset-password")
    public String showResetPage(@RequestParam("token") String token, Model model) {
        model.addAttribute("token", token);
        return "reset-password";
    }

    // 2. Naya password save karne ke liye
    @PostMapping("/reset-password")
    public String handleReset(@RequestParam("token") String token,
                              @RequestParam("password") String newPassword) {

        Optional<User> userOpt = userRepository.findByResetToken(token); // Repository mein ye method banana hoga
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            user.setPassword(passwordEncoder.encode(newPassword));
            user.setResetToken(null); // Token use hone ke baad delete kar dein
            userRepository.save(user);
            return "redirect:/auth/login?success=Password updated!";
        }
        return "redirect:/auth/login?error=Invalid link";
    }
}