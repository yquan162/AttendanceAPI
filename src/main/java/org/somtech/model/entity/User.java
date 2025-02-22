package org.somtech.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "users")
@NamedEntityGraph(
        name = "User.profile",
        attributeNodes = {
                @NamedAttributeNode("leadingSubteams"),
                @NamedAttributeNode("coLeadingSubteams"),
                @NamedAttributeNode("memberSubteams"),
        }
)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String username;
    private String password;
    private String role;

    @Column(name = "totp_secret")
    private String totpSecret;

    @Column(name = "totp_enabled")
    private boolean totpEnabled = false;

    @OneToMany(mappedBy = "lead", fetch = FetchType.LAZY)
    private Set<Subteam> leadingSubteams = new HashSet<>();

    @OneToMany(mappedBy = "user")
    private Set<SubteamCoLead> coLeadingSubteams = new HashSet<>();

    @OneToMany(mappedBy = "user")
    private Set<SubteamMember> memberSubteams = new HashSet<>();

    @Column(name = "real_name")
    private String realName = "";

    @Column(nullable = false, unique = true)
    private String email = "";

    // Constructor for basic user creation
    public User(String username, String password, String role) {
        this.username = username;
        this.password = password;
        this.role = role;
    }
    public String getRealName() { return realName; }
    public void setRealName(String realName) { this.realName = realName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public boolean isSysAdmin() {
        return "ROLE_SYSADMIN".equals(this.role);
    }
}

