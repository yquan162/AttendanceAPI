package org.somtech.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.*;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Service
public class JwtService {
    private static final Logger logger = LoggerFactory.getLogger(JwtService.class);

    /**
     * -- GETTER --
     *  Returns the access token expiration time in seconds
     */
    @Getter
    @Value("${jwt.expiration}")
    private long accessTokenExpirationTime;

    /**
     * -- GETTER --
     *  Get the configured key directory
     */
    @Getter
    @Value("${jwt.key-directory:#{T(java.nio.file.Paths).get('keys').toAbsolutePath().toString()}}")
    private String keyDirectory;

    @Value("${jwt.private-key-filename:jwt_private.key}")
    private String privateKeyFilename;

    @Value("${jwt.public-key-filename:jwt_public.key}")
    private String publicKeyFilename;

    /**
     * -- GETTER --
     *  Get the algorithm being used
     */
    @Getter
    @Value("${jwt.algorithm:RS512}")
    private String algorithm;

    /**
     * -- GETTER --
     *  Get the key size in bits
     */
    @Getter
    @Value("${jwt.key-size:4096}")
    private int keySize;

    private PrivateKey privateKey;
    private PublicKey publicKey;

    @PostConstruct
    public void init() {
        try {
            // Handle path creation safely, accounting for Windows path issues
            File keyDirFile = new File(keyDirectory);

            // Ensure directory exists
            if (!keyDirFile.exists()) {
                boolean created = keyDirFile.mkdirs();
                if (created) {
                    logger.info("Created key directory: {}", keyDirFile.getAbsolutePath());
                } else {
                    logger.warn("Could not create key directory: {}", keyDirFile.getAbsolutePath());
                }
            }

            // Use File objects to handle paths safely across operating systems
            File privateKeyFile = new File(keyDirFile, privateKeyFilename);
            File publicKeyFile = new File(keyDirFile, publicKeyFilename);

            // Check if keys exist
            boolean keysExist = privateKeyFile.exists() && publicKeyFile.exists();

            // Generate keys if they don't exist
            if (!keysExist) {
                logger.info("RSA keys not found. Generating new {} bit key pair in: {}", keySize, keyDirFile.getAbsolutePath());
                generateAndSaveKeyPair(privateKeyFile.toPath(), publicKeyFile.toPath(), keySize);
                logger.info("Generated RSA key pair successfully");
            }

            // Load keys
            loadRsaKeys(privateKeyFile.toPath(), publicKeyFile.toPath());
            logger.info("JWT Service initialized with {} algorithm using {} bit RSA keys", algorithm, keySize);

        } catch (Exception e) {
            logger.error("Error initializing JWT keys", e);
            throw new RuntimeException("Failed to initialize JWT keys", e);
        }
    }

    private void loadRsaKeys(Path privateKeyPath, Path publicKeyPath) throws Exception {
        // Load private key
        byte[] privateKeyBytes = Files.readAllBytes(privateKeyPath);
        PKCS8EncodedKeySpec privateKeySpec = new PKCS8EncodedKeySpec(privateKeyBytes);
        KeyFactory keyFactory = KeyFactory.getInstance("RSA");
        privateKey = keyFactory.generatePrivate(privateKeySpec);

        // Load public key
        byte[] publicKeyBytes = Files.readAllBytes(publicKeyPath);
        X509EncodedKeySpec publicKeySpec = new X509EncodedKeySpec(publicKeyBytes);
        publicKey = keyFactory.generatePublic(publicKeySpec);

        // Verify key pair validity with a simple sign and verify operation
        verifyKeyPair();
    }

    private void verifyKeyPair() throws Exception {
        // Simple verification to ensure the keys are a valid pair
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(privateKey);
        byte[] message = "test".getBytes();
        signature.update(message);
        byte[] signatureBytes = signature.sign();

        signature.initVerify(publicKey);
        signature.update(message);
        if (!signature.verify(signatureBytes)) {
            throw new InvalidKeyException("RSA key pair verification failed - keys do not match");
        }
    }

    private void generateAndSaveKeyPair(Path privateKeyPath, Path publicKeyPath, int keySize) throws Exception {
        // Generate key pair
        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
        keyGen.initialize(keySize, new SecureRandom());
        KeyPair keyPair = keyGen.generateKeyPair();

        // Save private key
        PKCS8EncodedKeySpec privateKeySpec = new PKCS8EncodedKeySpec(keyPair.getPrivate().getEncoded());
        Files.write(privateKeyPath, privateKeySpec.getEncoded());
        setRestrictedPermissions(privateKeyPath);

        // Save public key
        X509EncodedKeySpec publicKeySpec = new X509EncodedKeySpec(keyPair.getPublic().getEncoded());
        Files.write(publicKeyPath, publicKeySpec.getEncoded());

        // Save PEM versions for interoperability
        Path privateKeyPemPath = privateKeyPath.resolveSibling(privateKeyPath.getFileName().toString().replace(".key", ".pem"));
        Path publicKeyPemPath = publicKeyPath.resolveSibling(publicKeyPath.getFileName().toString().replace(".key", ".pem"));

        savePemFile(privateKeyPemPath, "PRIVATE KEY", keyPair.getPrivate().getEncoded());
        setRestrictedPermissions(privateKeyPemPath);
        savePemFile(publicKeyPemPath, "PUBLIC KEY", keyPair.getPublic().getEncoded());
    }

    private void setRestrictedPermissions(Path path) {
        try {
            File file = path.toFile();
            // Make the file readable/writable only by owner
            boolean result = file.setReadable(false, false) && // Not readable by anyone
                    file.setReadable(true, true) &&  // Readable by owner
                    file.setWritable(false, false) && // Not writable by anyone
                    file.setWritable(true, true);    // Writable by owner

            if (!result) {
                logger.warn("Could not set restrictive permissions on: {}", path);
            }
        } catch (Exception e) {
            // This may fail on some platforms
            logger.warn("Failed to set restricted permissions on: {}", path, e);
        }
    }

    private void savePemFile(Path path, String type, byte[] encoded) throws Exception {
        String encodedKey = Base64.getEncoder().encodeToString(encoded);
        StringBuilder pemBuilder = new StringBuilder();
        pemBuilder.append("-----BEGIN ").append(type).append("-----\n");

        int lineLength = 64;
        for (int i = 0; i < encodedKey.length(); i += lineLength) {
            int end = Math.min(i + lineLength, encodedKey.length());
            pemBuilder.append(encodedKey, i, end).append('\n');
        }

        pemBuilder.append("-----END ").append(type).append("-----\n");
        Files.writeString(path, pemBuilder.toString());
    }

    /**
     * Generates an access token for the given username
     */
    public String generateAccessToken(String username) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("type", "access");
        return buildToken(claims, username, accessTokenExpirationTime);
    }

    /**
     * Builds a token with the specified claims, subject, and expiration time
     */
    private String buildToken(Map<String, Object> claims, String subject, long expirationTime) {
        // In JJWT 0.12.x, the algorithm is automatically determined from the key type
        return Jwts.builder()
                .claims(claims)
                .subject(subject)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expirationTime * 1000))
                .signWith(privateKey) // SignatureAlgorithm is inferred from the key type
                .compact();
    }

    /**
     * Extracts the username from a token
     */
    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    /**
     * Extracts the expiration date from a token
     */
    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    /**
     * Extracts a specific claim from a token
     */
    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    /**
     * Extracts all claims from a token
     */
    private Claims extractAllClaims(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(publicKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (Exception e) {
            throw new JwtException("Invalid token: " + e.getMessage(), e);
        }
    }

    /**
     * Validates a token for a specific username
     */
    public boolean validateToken(String token, String username) {
        try {
            String extractedUsername = extractUsername(token);
            return extractedUsername.equals(username) && !isTokenExpired(token);
        } catch (JwtException e) {
            return false;
        }
    }

    /**
     * Checks if a token is expired
     */
    private boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

}