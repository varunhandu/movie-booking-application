package com.evergreen.bookings.service;

import java.util.List;
import java.util.Optional; // Make sure Optional is imported

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.evergreen.bookings.DTO.TokenTransfer;
import com.evergreen.bookings.entity.User;
import com.evergreen.bookings.exception.UserNotFoundException;
import com.evergreen.bookings.repository.UserRepo;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.security.SignatureException;


@Service
public class UserService {
    @Autowired
    UserRepo userRepo;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    JWTService jwtService;

    public List<User> getAllUsers() {
        return userRepo.findAll();
    }

    public User addNewUser(String username, String email, String password, Boolean isAdmin) throws Exception {
        // Check if email already exists
        Optional<User> existingUserByEmail = userRepo.findByEmail(email);
        if (existingUserByEmail.isPresent()) {
            throw new Exception("This Email is already registered: " + email);
        }
        // Check if username already exists
        Optional<User> existingUserByUsername = userRepo.findByUsername(username);
        if (existingUserByUsername.isPresent()) {
            throw new Exception("This Username is already taken: " + username);
        }

        var newUser = new User();
        newUser.setUsername(username);
        newUser.setEmail(email);
        newUser.setHashedPassword(passwordEncoder.encode(password));
        newUser.setAdmin(isAdmin);
        return userRepo.save(newUser);
    }

    public TokenTransfer authenticateUser(String username, String password) throws UserNotFoundException {
        var userOptional = userRepo.findByUsername(username);

        if (userOptional.isEmpty()) {
            throw new UserNotFoundException("User not found with username: " + username);
        }

        User user = userOptional.get();
        if (!passwordEncoder.matches(password, user.getHashedPassword())) {
            throw new UserNotFoundException("Invalid credentials for user: " + username);
        }

        String accessToken = jwtService.createAccessToken(user);
        String refreshToken = jwtService.createRefreshToken(user);

        return new TokenTransfer(accessToken, refreshToken, "User Logged In Successfully!");
    }

    public TokenTransfer refreshAuthTokens(String refreshToken)
            throws UserNotFoundException, SignatureException, ExpiredJwtException {
        try {
            Claims claims = jwtService.extractAllClaims(refreshToken);

            String userId = claims.getSubject();
            User user = userRepo.findById(Integer.parseInt(userId))
                                .orElseThrow(() -> new UserNotFoundException("User not found from refresh token."));

            String newAccessToken = jwtService.createAccessToken(user);
            String newRefreshToken = jwtService.createRefreshToken(user);
            return new TokenTransfer(newAccessToken, newRefreshToken, "Tokens refreshed successfully!");

        } catch (ExpiredJwtException e) {
            throw e;
        } catch (SignatureException e) {
            throw e;
        } catch (Exception e) { // Catch broader exceptions
            System.err.println("Error during token refresh: " + e.getMessage());
            e.printStackTrace(); // Log stack trace for debugging
            throw new UserNotFoundException("Invalid refresh token or user data processing error: " + e.getMessage(), e);
        }
    }

    // ADD THIS METHOD BACK
    public boolean isUserAdmin(String username) throws UserNotFoundException {
        Optional<User> userOptional = userRepo.findByUsername(username);
        if (userOptional.isEmpty()) {
            throw new UserNotFoundException("User not found with username: " + username);
        }
        return userOptional.get().isAdmin();
    }
}