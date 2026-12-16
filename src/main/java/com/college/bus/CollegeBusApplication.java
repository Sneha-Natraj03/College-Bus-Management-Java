package com.college.bus;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

@SpringBootApplication
public class CollegeBusApplication {
    public static void main(String[] args) { SpringApplication.run(CollegeBusApplication.class, args); }

    // Runs once when Spring Boot starts. It checks the database and creates the admin account if missing.
    @Bean
    CommandLineRunner seedAdministrator(MongoTemplate mongo) {
        return args -> {
            String email = System.getenv().getOrDefault("ADMIN_EMAIL", "admin@college.com").trim().toLowerCase();
            String password = System.getenv().getOrDefault("ADMIN_PASSWORD", "admin123");
            Query q = Query.query(Criteria.where("email").is(email));
            if (!mongo.exists(q, "users")) {
                String salt = randomSalt();
                mongo.upsert(q, new Update().set("email", email).set("name", "Administrator")
                    .set("role", "admin").set("salt", salt).set("passwordHash", hashPassword(password, salt)), "users");
            }
            System.out.println("College Bus Management connected to MongoDB.");
        };
    }

    // Same SHA-256(salt + password), Base64 format used by the supplied Python backend.
    public static String hashPassword(String password, String salt) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return Base64.getEncoder().encodeToString(digest.digest((salt + password).getBytes(StandardCharsets.UTF_8)));
    }
    public static String randomSalt() {
        byte[] bytes = new byte[16]; new java.security.SecureRandom().nextBytes(bytes); return HexFormat.of().formatHex(bytes);
    }
}
