package com.realestate.controller;

import com.realestate.config.AuthInterceptor;
import com.realestate.dao.AdminDAO;
import com.realestate.model.Admin;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AdminDAO adminDAO;

    public AuthController(AdminDAO adminDAO) {
        this.adminDAO = adminDAO;
    }

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody Map<String, String> body, HttpServletRequest request) {
        Admin admin = adminDAO.login(body.get("username"), body.get("password"));
        HttpSession oldSession = request.getSession(false);
        if (oldSession != null) {
            oldSession.invalidate();
        }
        HttpSession session = request.getSession(true);
        session.setAttribute(AuthInterceptor.SESSION_ADMIN_ID, admin.getAdminId());
        session.setAttribute(AuthInterceptor.SESSION_ADMIN_USERNAME, admin.getUsername());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("adminId", admin.getAdminId());
        res.put("username", admin.getUsername());
        res.put("message", "Login successful");
        return res;
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody Map<String, String> body) {
        Admin created = adminDAO.register(body.get("username"), body.get("password"));
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("adminId", created.getAdminId());
        res.put("username", created.getUsername());
        res.put("message", "Admin account registered successfully");
        return ResponseEntity.status(HttpStatus.CREATED).body(res);
    }

    @PostMapping("/change-password")
    public Map<String, Object> changePassword(@RequestBody Map<String, String> body, HttpSession session) {
        String username = (String) session.getAttribute(AuthInterceptor.SESSION_ADMIN_USERNAME);
        adminDAO.changePassword(username, body.get("currentPassword"), body.get("newPassword"));
        return Map.of("message", "Password updated successfully");
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(HttpSession session) {
        session.invalidate();
        return Map.of("message", "Logged out successfully");
    }

    @GetMapping("/me")
    public Map<String, Object> me(HttpSession session) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("adminId", session.getAttribute(AuthInterceptor.SESSION_ADMIN_ID));
        res.put("username", session.getAttribute(AuthInterceptor.SESSION_ADMIN_USERNAME));
        return res;
    }
}
