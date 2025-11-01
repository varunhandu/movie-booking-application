package com.evergreen.bookings.service;

import java.security.KeyFactory;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Date;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.evergreen.bookings.entity.User;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.SignatureAlgorithm;
import io.jsonwebtoken.security.SignatureException;

@Service
public class JWTService {

    private static final SignatureAlgorithm alg = Jwts.SIG.RS512;
    private final PrivateKey signingKey; // The private key used for signing JWTs
    private final PublicKey verificationKey;
    private static final Integer ACCESS_EXPIRY_SECONDS = 300 * 400;
    private static final Integer REFERSH_EXPIRY_SECONDS = 15 * 60 * 60 * 60;

    public JWTService(@Value("${jwt.access.private-key-base64}") String privateKeyBase64, // Inject private key string
            @Value("${jwt.access.public-key-base64}") String publicKeyBase64)   // Inject public key string
            throws NoSuchAlgorithmException, InvalidKeySpecException {

        byte[] privateKeyBytes = Decoders.BASE64.decode(privateKeyBase64);
        PKCS8EncodedKeySpec privateKeySpec = new PKCS8EncodedKeySpec(privateKeyBytes);
        KeyFactory keyFactory = KeyFactory.getInstance("RSA"); // Specify the algorithm (RSA)
        this.signingKey = keyFactory.generatePrivate(privateKeySpec);

        // Decode the Base64 public key string and convert it into a PublicKey object
        byte[] publicKeyBytes = Decoders.BASE64.decode(publicKeyBase64);
        X509EncodedKeySpec publicKeySpec = new X509EncodedKeySpec(publicKeyBytes);
        this.verificationKey = keyFactory.generatePublic(publicKeySpec);

        System.out.println("JWTService initialized with PERSISTENT RSA keys. This key pair will remain the same across restarts.");
    }

    public PublicKey getPublicKey() {
        return this.verificationKey;
    }

    public String createAccessToken(User user) {
        Instant expirationInstant = Instant.now().plusSeconds(ACCESS_EXPIRY_SECONDS);
        System.out.println("DEBUG JWT: Creating Access Token for user " + user.getUserId() + ". Expiry set to: " + Date.from(expirationInstant) + " (Local Time)");
        return Jwts.builder()
                    .signWith(this.signingKey, alg)
                    .subject(String.valueOf(user.getUserId()))
                    .claims(Map.of("username", user.getUsername(), "isAdmin", user.isAdmin()))
                    .expiration(Date.from(Instant.now().plusSeconds(ACCESS_EXPIRY_SECONDS)))
                    .compact();
    }

    public String createNewAccessToken(String refreshToken) throws SignatureException {
        var parsedRefreshToken = Jwts.parser()
                                        .verifyWith(getPublicKey())
                                        .build()
                                        .parseSignedClaims(refreshToken);
        return Jwts.builder()
                    .signWith(this.signingKey, alg)
                    .subject(parsedRefreshToken.getPayload().getSubject())
                    .claims(parsedRefreshToken.getPayload())
                    .expiration(Date.from(Instant.now().plusSeconds(ACCESS_EXPIRY_SECONDS)))
                    .compact();
    }

       public Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getPublicKey()) // Verifies the token using the public key
                .build()
                .parseSignedClaims(token) // Parses the token and validates its signature and expiration
                .getPayload(); // Returns the claims (payload)
    }

    public String createRefreshToken(User user) {
        return Jwts.builder()
                    .signWith(this.signingKey, alg)
                    .subject(String.valueOf(user.getUserId()))
                    .claims(Map.of("username", user.getUsername(), "isAdmin", user.isAdmin()))
                    .expiration(Date.from(Instant.now().plusSeconds(REFERSH_EXPIRY_SECONDS)))
                    .compact();
    }
}
