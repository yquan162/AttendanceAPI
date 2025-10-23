package org.somtech.model.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"lead", "coLeads", "members", "team"})
@EqualsAndHashCode(exclude = {"lead", "coLeads", "members", "team"})
@Entity
public class Subteam {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    private String description;

    @ManyToOne
    @JoinColumn(name = "lead_id")
    private User lead;

    @ManyToOne
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @OneToMany(mappedBy = "subteam", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<SubteamCoLead> coLeads = new HashSet<>();

    @OneToMany(mappedBy = "subteam", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<SubteamMember> members = new HashSet<>();

    @Column(name = "created_at")
    private LocalDateTime createdAt;
}
